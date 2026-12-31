package com.example.data

import android.content.Context
import com.example.R
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.FirebaseFirestoreSettings
import com.google.firebase.firestore.PersistentCacheSettings
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

fun provideDinoFirestore(context: Context): FirebaseFirestore {
    val dbId = context.applicationContext.getString(R.string.firestore_database_id)
    val db = FirebaseFirestore.getInstance(dbId)
    try {
        // Explicit offline caching so notes, flashcards, profiles, and plans work offline.
        val settings = FirebaseFirestoreSettings.Builder()
            .setLocalCacheSettings(
                PersistentCacheSettings.newBuilder()
                    .setSizeBytes(FirebaseFirestoreSettings.CACHE_SIZE_UNLIMITED)
                    .build()
            )
            .build()
        db.firestoreSettings = settings
    } catch (_: IllegalStateException) {
        // Already initialized/used in this process — safe to ignore.
    }
    return db
}

class DinoRepository(private val db: FirebaseFirestore) {

    constructor(context: Context) : this(provideDinoFirestore(context))

    private val auth = Firebase.auth

    private fun requireUserId(): String =
        auth.currentUser?.uid?.takeIf { it.isNotBlank() }
            ?: throw IllegalStateException("Please sign in with Google to continue.")

    private fun todayIso(): String =
        SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())

    private fun yesterdayIso(): String {
        val cal = java.util.Calendar.getInstance()
        cal.add(java.util.Calendar.DAY_OF_YEAR, -1)
        return SimpleDateFormat("yyyy-MM-dd", Locale.US).format(cal.time)
    }

    private fun <T> Flow<T>.handleStreamError(uid: String, path: String, op: OperationType): Flow<T> =
        catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val ex = firestoreError ?: (error as? Exception)
            if (ex != null && auth.currentUser?.uid == uid) {
                handleFirestoreError(ex, op, path)
            }
            throw error
        }

    // --- PROFILE & LEARNING MEMORY ---
    fun observeProfile(): Flow<UserProfile?> = flow {
        val uid = requireUserId()
        val path = "users/$uid"
        emitAll(
            db.collection("users").document(uid)
                .snapshots()
                .map { snap ->
                    if (!snap.exists()) null
                    else snap.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .handleStreamError(uid, path, OperationType.GET)
        )
    }

    suspend fun ensureProfileInitialized(displayName: String): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "users/$uid"
        return try {
            val docRef = db.collection("users").document(uid)
            val snap = docRef.get().await()
            if (!snap.exists()) {
                val safeName = displayName.trim().ifBlank { "Student" }.take(80)
                val payload = mapOf(
                    "userId" to uid,
                    "displayName" to safeName,
                    "classLevel" to "Class 10 CBSE",
                    "explanationMode" to ExplanationMode.STANDARD.name,
                    "subjects" to listOf("Mathematics", "Science", "English", "Social Science"),
                    "learningGoals" to "Master core concepts and score well in exams",
                    "dailyGoalMinutes" to 30L,
                    "darkTheme" to true,
                    "remindersEnabled" to false,
                    "currentStreak" to 0L,
                    "longestStreak" to 0L,
                    "lastActiveDate" to "",
                    "studyDates" to emptyList<String>(),
                    "totalSessions" to 0L,
                    "totalStudyMinutes" to 0L,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun updateProfilePreferences(
        displayName: String,
        classLevel: String,
        explanationMode: ExplanationMode,
        subjects: List<String>,
        learningGoals: String,
        dailyGoalMinutes: Long,
        darkTheme: Boolean,
        remindersEnabled: Boolean
    ): Result<Unit> {
        var path = "users/unknown"
        return try {
            val uid = requireUserId()
            path = "users/$uid"
            val payload = mapOf(
                "displayName" to displayName.trim().ifBlank { "Student" }.take(80),
                "classLevel" to classLevel.trim().ifBlank { "Class 10 CBSE" }.take(40),
                "explanationMode" to explanationMode.name,
                "subjects" to subjects.map { it.trim() }.filter { it.isNotBlank() }.take(20),
                "learningGoals" to learningGoals.trim().take(500),
                "dailyGoalMinutes" to dailyGoalMinutes.coerceIn(5L, 600L),
                "darkTheme" to darkTheme,
                "remindersEnabled" to remindersEnabled,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            db.collection("users").document(uid).update(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun recordMeaningfulStudyActivity(minutesAdded: Long): Result<Unit> {
        var path = "users/unknown"
        return try {
            val uid = requireUserId()
            path = "users/$uid"
            val ref = db.collection("users").document(uid)
            val snap = ref.get().await()
            if (!snap.exists()) return Result.success(Unit)
            val profile = snap.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                ?: return Result.success(Unit)
            val today = todayIso()
            val yesterday = yesterdayIso()
            val newStreak = when (profile.lastActiveDate) {
                today -> profile.currentStreak.coerceAtLeast(1L)
                yesterday -> profile.currentStreak + 1L
                else -> 1L
            }
            val newLongest = maxOf(profile.longestStreak, newStreak)
            val updatedDates = (profile.studyDates + today).distinct().takeLast(366)
            ref.update(
                mapOf(
                    "currentStreak" to newStreak,
                    "longestStreak" to newLongest,
                    "lastActiveDate" to today,
                    "studyDates" to updatedDates,
                    "totalSessions" to FieldValue.increment(1L),
                    "totalStudyMinutes" to FieldValue.increment(minutesAdded.coerceIn(1L, 240L)),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun clearLearningMemory(): Result<Unit> {
        var path = "users/unknown"
        return try {
            val uid = requireUserId()
            path = "users/$uid"
            db.collection("users").document(uid).update(
                mapOf(
                    "learningGoals" to "",
                    "subjects" to listOf("Mathematics", "Science"),
                    "explanationMode" to ExplanationMode.STANDARD.name,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- SMART NOTES & FLASHCARDS ---
    fun observeNotes(): Flow<List<StudyNote>> = flow {
        val uid = requireUserId()
        val path = "users/$uid/notes"
        emitAll(
            db.collection("users").document(uid).collection("notes")
                .orderBy("updatedAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { it.toObjects(StudyNote::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .handleStreamError(uid, path, OperationType.LIST)
        )
    }

    suspend fun saveNote(
        existingId: String? = null,
        title: String,
        subject: String,
        chapter: String,
        content: String,
        summary: String = "",
        formulas: String = "",
        flashcardsJson: String = "[]"
    ): Result<String> {
        var path = "users/unknown/notes"
        return try {
            val uid = requireUserId()
            val col = db.collection("users").document(uid).collection("notes")
            val safeTitle = title.trim().ifBlank { "Study Note" }.take(160)
            val safeSubject = subject.trim().ifBlank { "General" }.take(80)
            val safeContent = content.trim().ifBlank { safeTitle }.take(40000)

            if (existingId.isNullOrBlank()) {
                val docRef = col.document()
                path = docRef.path
                val payload = mapOf(
                    "userId" to uid,
                    "title" to safeTitle,
                    "subject" to safeSubject,
                    "chapter" to chapter.trim().take(120),
                    "content" to safeContent,
                    "summary" to summary.trim().take(10000),
                    "formulas" to formulas.trim().take(10000),
                    "flashcardsJson" to flashcardsJson.take(30000),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.set(payload).await()
                Result.success(docRef.id)
            } else {
                val docRef = col.document(existingId)
                path = docRef.path
                docRef.update(
                    mapOf(
                        "title" to safeTitle,
                        "subject" to safeSubject,
                        "chapter" to chapter.trim().take(120),
                        "content" to safeContent,
                        "summary" to summary.trim().take(10000),
                        "formulas" to formulas.trim().take(10000),
                        "flashcardsJson" to flashcardsJson.take(30000),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
                Result.success(existingId)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteNote(noteId: String): Result<Unit> {
        var path = "users/unknown/notes/$noteId"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid).collection("notes").document(noteId)
            path = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- TUTOR CHATS ---
    fun observeChats(): Flow<List<TutorChat>> = flow {
        val uid = requireUserId()
        val path = "users/$uid/chats"
        emitAll(
            db.collection("users").document(uid).collection("chats")
                .orderBy("updatedAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { it.toObjects(TutorChat::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .handleStreamError(uid, path, OperationType.LIST)
        )
    }

    suspend fun saveChat(
        chatId: String?,
        title: String,
        subject: String,
        mode: ExplanationMode,
        messages: List<ChatMessage>
    ): Result<String> {
        var path = "users/unknown/chats"
        return try {
            val uid = requireUserId()
            val col = db.collection("users").document(uid).collection("chats")
            val json = JsonCodec.encodeMessages(messages).take(120000)
            val safeTitle = title.trim().ifBlank { "Study Chat" }.take(160)
            if (chatId.isNullOrBlank()) {
                val docRef = col.document()
                path = docRef.path
                docRef.set(
                    mapOf(
                        "userId" to uid,
                        "title" to safeTitle,
                        "subject" to subject.trim().ifBlank { "General" }.take(80),
                        "explanationMode" to mode.name,
                        "messagesJson" to json,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
                Result.success(docRef.id)
            } else {
                val docRef = col.document(chatId)
                path = docRef.path
                docRef.update(
                    mapOf(
                        "title" to safeTitle,
                        "subject" to subject.trim().ifBlank { "General" }.take(80),
                        "explanationMode" to mode.name,
                        "messagesJson" to json,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
                Result.success(chatId)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteChat(chatId: String): Result<Unit> {
        var path = "users/unknown/chats/$chatId"
        return try {
            val uid = requireUserId()
            val ref = db.collection("users").document(uid).collection("chats").document(chatId)
            path = ref.path
            ref.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- QUIZ ATTEMPTS ---
    fun observeQuizAttempts(): Flow<List<QuizAttempt>> = flow {
        val uid = requireUserId()
        val path = "users/$uid/quizAttempts"
        emitAll(
            db.collection("users").document(uid).collection("quizAttempts")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { it.toObjects(QuizAttempt::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .handleStreamError(uid, path, OperationType.LIST)
        )
    }

    suspend fun saveQuizAttempt(
        topic: String,
        subject: String,
        classLevel: String,
        difficulty: String,
        score: Int,
        totalQuestions: Int,
        weakTopics: List<String>,
        durationSeconds: Int
    ): Result<Unit> {
        var path = "users/unknown/quizAttempts"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid).collection("quizAttempts").document()
            path = docRef.path
            val safeTotal = totalQuestions.coerceIn(1, 200)
            val safeScore = score.coerceIn(0, safeTotal)
            val pct = ((safeScore.toFloat() / safeTotal) * 100f).toInt().coerceIn(0, 100)
            docRef.set(
                mapOf(
                    "userId" to uid,
                    "topic" to topic.trim().ifBlank { "Practice Test" }.take(160),
                    "subject" to subject.trim().ifBlank { "General" }.take(80),
                    "classLevel" to classLevel.take(40),
                    "difficulty" to difficulty.take(40),
                    "score" to safeScore.toLong(),
                    "totalQuestions" to safeTotal.toLong(),
                    "percentage" to pct.toLong(),
                    "weakTopics" to weakTopics.distinct().take(20),
                    "durationSeconds" to durationSeconds.coerceIn(0, 86400).toLong(),
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    // --- STUDY PLANNER ---
    fun observeStudyPlans(): Flow<List<StudyPlanTask>> = flow {
        val uid = requireUserId()
        val path = "users/$uid/studyPlans"
        emitAll(
            db.collection("users").document(uid).collection("studyPlans")
                .orderBy("targetDate", Query.Direction.ASCENDING)
                .snapshots()
                .map { it.toObjects(StudyPlanTask::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .handleStreamError(uid, path, OperationType.LIST)
        )
    }

    suspend fun addStudyPlanTask(
        subject: String,
        chapter: String,
        targetDate: String,
        goal: String,
        priority: PlanPriority
    ): Result<Unit> {
        var path = "users/unknown/studyPlans"
        return try {
            val uid = requireUserId()
            val ref = db.collection("users").document(uid).collection("studyPlans").document()
            path = ref.path
            ref.set(
                mapOf(
                    "userId" to uid,
                    "subject" to subject.trim().ifBlank { "General" }.take(80),
                    "chapter" to chapter.trim().ifBlank { "Revision" }.take(160),
                    "targetDate" to targetDate.trim().ifBlank { todayIso() }.take(30),
                    "goal" to goal.trim().take(400),
                    "completed" to false,
                    "priority" to priority.name,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun toggleStudyPlanTask(taskId: String, completed: Boolean): Result<Unit> {
        var path = "users/unknown/studyPlans/$taskId"
        return try {
            val uid = requireUserId()
            val ref = db.collection("users").document(uid).collection("studyPlans").document(taskId)
            path = ref.path
            ref.update(
                mapOf(
                    "completed" to completed,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun rescheduleStudyPlanTask(taskId: String, newDate: String): Result<Unit> {
        var path = "users/unknown/studyPlans/$taskId"
        return try {
            val uid = requireUserId()
            val ref = db.collection("users").document(uid).collection("studyPlans").document(taskId)
            path = ref.path
            ref.update(
                mapOf(
                    "targetDate" to newDate.trim().take(30),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteStudyPlanTask(taskId: String): Result<Unit> {
        var path = "users/unknown/studyPlans/$taskId"
        return try {
            val uid = requireUserId()
            val ref = db.collection("users").document(uid).collection("studyPlans").document(taskId)
            path = ref.path
            ref.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- WHITEBOARDS ---
    fun observeWhiteboards(): Flow<List<WhiteboardNote>> = flow {
        val uid = requireUserId()
        val path = "users/$uid/whiteboards"
        emitAll(
            db.collection("users").document(uid).collection("whiteboards")
                .orderBy("updatedAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { it.toObjects(WhiteboardNote::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .handleStreamError(uid, path, OperationType.LIST)
        )
    }

    suspend fun saveWhiteboard(
        title: String,
        subject: String,
        strokesJson: String,
        aiExplanation: String
    ): Result<String> {
        var path = "users/unknown/whiteboards"
        return try {
            val uid = requireUserId()
            val ref = db.collection("users").document(uid).collection("whiteboards").document()
            path = ref.path
            ref.set(
                mapOf(
                    "userId" to uid,
                    "title" to title.trim().ifBlank { "Whiteboard Sketch" }.take(160),
                    "subject" to subject.trim().ifBlank { "General" }.take(80),
                    "strokesJson" to strokesJson.take(180000),
                    "aiExplanation" to aiExplanation.take(20000),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(ref.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    // --- PDF DOCUMENTS ---
    fun observeDocuments(): Flow<List<UploadedDocument>> = flow {
        val uid = requireUserId()
        val path = "users/$uid/documents"
        emitAll(
            db.collection("users").document(uid).collection("documents")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { it.toObjects(UploadedDocument::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .handleStreamError(uid, path, OperationType.LIST)
        )
    }

    suspend fun saveDocument(
        fileName: String,
        subject: String,
        localPath: String,
        extractedText: String,
        summary: String,
        docKind: String
    ): Result<String> {
        var path = "users/unknown/documents"
        return try {
            val uid = requireUserId()
            val ref = db.collection("users").document(uid).collection("documents").document()
            path = ref.path
            ref.set(
                mapOf(
                    "userId" to uid,
                    "fileName" to fileName.trim().ifBlank { "Document.pdf" }.take(180),
                    "subject" to subject.trim().ifBlank { "General" }.take(80),
                    "localPath" to localPath.take(500),
                    "extractedText" to extractedText.take(150000),
                    "summary" to summary.take(30000),
                    "docKind" to if (docKind == "GENERATED_PDF") "GENERATED_PDF" else "UPLOADED_PDF",
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(ref.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteDocument(docId: String): Result<Unit> {
        var path = "users/unknown/documents/$docId"
        return try {
            val uid = requireUserId()
            val ref = db.collection("users").document(uid).collection("documents").document(docId)
            path = ref.path
            ref.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }
}
