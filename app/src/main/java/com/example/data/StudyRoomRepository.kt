package com.example.data

import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.security.SecureRandom

class StudyRoomRepository(private val db: FirebaseFirestore) {

    private val auth = Firebase.auth
    private val codeChars = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
    private val random = SecureRandom()

    private fun requireUserId(): String =
        auth.currentUser?.uid?.takeIf { it.isNotBlank() }
            ?: throw IllegalStateException("Please sign in with Google to access Study Rooms.")

    private fun generateInviteCode(): String =
        buildString { repeat(6) { append(codeChars[random.nextInt(codeChars.length)]) } }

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

    fun observeMyRooms(): Flow<List<StudyRoom>> = flow {
        val uid = requireUserId()
        val path = "studyRooms"
        emitAll(
            db.collection("studyRooms")
                .whereArrayContains("memberUids", uid)
                .snapshots()
                .map { snap ->
                    snap.toObjects(StudyRoom::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.updatedAt?.toDate()?.time ?: 0L }
                }
                .handleStreamError(uid, path, OperationType.LIST)
        )
    }

    suspend fun createRoom(
        name: String,
        subject: String,
        classLevel: String,
        description: String,
        ownerName: String
    ): Result<StudyRoom> {
        var path = "studyRooms"
        return try {
            val uid = requireUserId()
            val roomRef = db.collection("studyRooms").document()
            path = roomRef.path
            val inviteCode = generateInviteCode()
            val safeName = name.trim().take(100)
            require(safeName.length >= 2) { "Room name must be at least 2 characters." }
            val safeSubject = subject.trim().ifBlank { "General" }.take(80)
            val safeClass = classLevel.trim().ifBlank { "Class 10 CBSE" }.take(40)
            val safeOwner = ownerName.trim().ifBlank { "Student" }.take(80)
            val safeDesc = description.trim().take(400)

            val batch = db.batch()
            batch.set(
                roomRef,
                mapOf(
                    "ownerId" to uid,
                    "ownerName" to safeOwner,
                    "name" to safeName,
                    "subject" to safeSubject,
                    "classLevel" to safeClass,
                    "inviteCode" to inviteCode,
                    "description" to safeDesc,
                    "memberUids" to listOf(uid),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.set(
                db.collection("roomInvites").document(inviteCode),
                mapOf(
                    "roomId" to roomRef.id,
                    "ownerId" to uid,
                    "roomName" to safeName,
                    "subject" to safeSubject,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(
                StudyRoom(
                    id = roomRef.id,
                    ownerId = uid,
                    ownerName = safeOwner,
                    name = safeName,
                    subject = safeSubject,
                    classLevel = safeClass,
                    inviteCode = inviteCode,
                    description = safeDesc,
                    memberUids = listOf(uid)
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun joinRoomByCode(rawCode: String): Result<String> {
        val code = rawCode.trim().uppercase().replace("DINOAI://ROOM/", "").replace(Regex("[^A-Z0-9]"), "")
        if (code.length < 4 || code.length > 12) {
            return Result.failure(IllegalArgumentException("Enter a valid invite code (e.g. DINO7X)."))
        }
        var path = "roomInvites/$code"
        return try {
            val uid = requireUserId()
            val inviteSnap = db.collection("roomInvites").document(code).get().await()
            if (!inviteSnap.exists()) {
                return Result.failure(IllegalArgumentException("No study room found for code '$code'."))
            }
            val roomId = inviteSnap.getString("roomId")
                ?: return Result.failure(IllegalStateException("Invalid invite record."))
            val roomRef = db.collection("studyRooms").document(roomId)
            path = roomRef.path
            roomRef.update(
                mapOf(
                    "memberUids" to FieldValue.arrayUnion(uid),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(roomId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun leaveRoom(room: StudyRoom): Result<Unit> {
        var path = "studyRooms/${room.id}"
        return try {
            val uid = requireUserId()
            if (room.ownerId == uid) {
                return Result.failure(IllegalArgumentException("Room owners should delete the room instead of leaving."))
            }
            val roomRef = db.collection("studyRooms").document(room.id)
            path = roomRef.path
            roomRef.update(
                mapOf(
                    "memberUids" to FieldValue.arrayRemove(uid),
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

    fun observeSharedItems(roomId: String): Flow<List<RoomSharedItem>> = flow {
        val uid = requireUserId()
        val path = "studyRooms/$roomId/sharedItems"
        emitAll(
            db.collection("studyRooms").document(roomId).collection("sharedItems")
                .whereArrayContains("memberUids", uid)
                .snapshots()
                .map { snap ->
                    snap.toObjects(RoomSharedItem::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
                }
                .handleStreamError(uid, path, OperationType.LIST)
        )
    }

    suspend fun shareItemToRoom(
        room: StudyRoom,
        authorName: String,
        itemType: RoomItemType,
        title: String,
        body: String
    ): Result<Unit> {
        var path = "studyRooms/${room.id}/sharedItems"
        return try {
            val uid = requireUserId()
            val ref = db.collection("studyRooms").document(room.id).collection("sharedItems").document()
            path = ref.path
            val members = (room.memberUids + uid).distinct().take(25)
            ref.set(
                mapOf(
                    "roomId" to room.id,
                    "ownerId" to uid,
                    "authorName" to authorName.trim().ifBlank { "Student" }.take(80),
                    "memberUids" to members,
                    "itemType" to itemType.name,
                    "title" to title.trim().ifBlank { itemType.label }.take(160),
                    "body" to body.trim().ifBlank { title }.take(120000),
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

    fun observeGroupQuizzes(roomId: String): Flow<List<GroupQuiz>> = flow {
        val uid = requireUserId()
        val path = "studyRooms/$roomId/groupQuizzes"
        emitAll(
            db.collection("studyRooms").document(roomId).collection("groupQuizzes")
                .whereArrayContains("memberUids", uid)
                .snapshots()
                .map { snap ->
                    snap.toObjects(GroupQuiz::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
                }
                .handleStreamError(uid, path, OperationType.LIST)
        )
    }

    suspend fun publishGroupQuiz(
        room: StudyRoom,
        authorName: String,
        title: String,
        subject: String,
        questions: List<QuizQuestion>
    ): Result<Unit> {
        var path = "studyRooms/${room.id}/groupQuizzes"
        return try {
            val uid = requireUserId()
            val ref = db.collection("studyRooms").document(room.id).collection("groupQuizzes").document()
            path = ref.path
            val members = (room.memberUids + uid).distinct().take(25)
            ref.set(
                mapOf(
                    "roomId" to room.id,
                    "ownerId" to uid,
                    "authorName" to authorName.trim().ifBlank { "Student" }.take(80),
                    "memberUids" to members,
                    "title" to title.trim().ifBlank { "Group Practice Test" }.take(160),
                    "subject" to subject.trim().ifBlank { room.subject }.take(80),
                    "questionsJson" to JsonCodec.encodeQuizQuestions(questions).take(120000),
                    "questionCount" to questions.size.coerceIn(1, 50).toLong(),
                    "status" to "OPEN",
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

    fun observeQuizSubmissions(roomId: String, quizId: String): Flow<List<GroupQuizSubmission>> = flow {
        val uid = requireUserId()
        val path = "studyRooms/$roomId/groupQuizzes/$quizId/submissions"
        emitAll(
            db.collection("studyRooms").document(roomId)
                .collection("groupQuizzes").document(quizId)
                .collection("submissions")
                .whereArrayContains("memberUids", uid)
                .snapshots()
                .map { snap ->
                    snap.toObjects(GroupQuizSubmission::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.score }
                }
                .handleStreamError(uid, path, OperationType.LIST)
        )
    }

    suspend fun submitGroupQuizScore(
        room: StudyRoom,
        quizId: String,
        displayName: String,
        score: Int,
        totalQuestions: Int
    ): Result<Unit> {
        var path = "studyRooms/${room.id}/groupQuizzes/$quizId/submissions"
        return try {
            val uid = requireUserId()
            val ref = db.collection("studyRooms").document(room.id)
                .collection("groupQuizzes").document(quizId)
                .collection("submissions").document(uid)
            path = ref.path
            val safeTotal = totalQuestions.coerceIn(1, 50)
            val safeScore = score.coerceIn(0, safeTotal)
            val members = (room.memberUids + uid).distinct().take(25)
            ref.set(
                mapOf(
                    "userId" to uid,
                    "displayName" to displayName.trim().ifBlank { "Student" }.take(80),
                    "memberUids" to members,
                    "score" to safeScore.toLong(),
                    "totalQuestions" to safeTotal.toLong(),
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

    suspend fun deleteRoom(room: StudyRoom): Result<Unit> {
        var path = "studyRooms/${room.id}"
        return try {
            val uid = requireUserId()
            require(room.ownerId == uid) { "Only the room owner can delete this room." }
            val batch = db.batch()
            batch.delete(db.collection("studyRooms").document(room.id))
            batch.delete(db.collection("roomInvites").document(room.inviteCode))
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }
}
