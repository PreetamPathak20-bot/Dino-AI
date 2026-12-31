package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class ExplanationMode(val label: String, val subtitle: String) {
    ELI7("Explain Like I'm 7", "Fun stories & super simple words"),
    BEGINNER("Beginner", "Foundations first with gentle steps"),
    STANDARD("Standard", "Clear textbook-level mastery"),
    ADVANCED("Advanced", "Deep intuition & derivations"),
    EXAM_PREP("Exam Prep", "CBSE board keywords & scoring tips");

    companion object {
        fun safeValueOf(raw: String?): ExplanationMode =
            entries.firstOrNull { it.name == raw } ?: STANDARD
    }
}

enum class PlanPriority(val label: String) {
    LOW("Low"),
    MEDIUM("Medium"),
    HIGH("High");

    companion object {
        fun safeValueOf(raw: String?): PlanPriority =
            entries.firstOrNull { it.name == raw } ?: MEDIUM
    }
}

enum class RoomItemType(val label: String) {
    NOTE("Note"),
    WHITEBOARD("Whiteboard"),
    MESSAGE("Message");

    companion object {
        fun safeValueOf(raw: String?): RoomItemType =
            entries.firstOrNull { it.name == raw } ?: MESSAGE
    }
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "Student",
    val classLevel: String = "Class 10 CBSE",
    val explanationMode: String = ExplanationMode.STANDARD.name,
    val subjects: List<String> = listOf("Mathematics", "Science", "English", "Social Science"),
    val learningGoals: String = "Build strong concepts and ace upcoming exams",
    val dailyGoalMinutes: Long = 30L,
    val darkTheme: Boolean = true,
    val remindersEnabled: Boolean = false,
    val currentStreak: Long = 0L,
    val longestStreak: Long = 0L,
    val lastActiveDate: String = "",
    val studyDates: List<String> = emptyList(),
    val totalSessions: Long = 0L,
    val totalStudyMinutes: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class StudyNote(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val subject: String = "General",
    val chapter: String = "",
    val content: String = "",
    val summary: String = "",
    val formulas: String = "",
    val flashcardsJson: String = "[]",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class TutorChat(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "New Study Chat",
    val subject: String = "General",
    val explanationMode: String = ExplanationMode.STANDARD.name,
    val messagesJson: String = "[]",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class QuizAttempt(
    @DocumentId val id: String = "",
    val userId: String = "",
    val topic: String = "",
    val subject: String = "",
    val classLevel: String = "Class 10 CBSE",
    val difficulty: String = "Standard",
    val score: Long = 0L,
    val totalQuestions: Long = 0L,
    val percentage: Long = 0L,
    val weakTopics: List<String> = emptyList(),
    val durationSeconds: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class StudyPlanTask(
    @DocumentId val id: String = "",
    val userId: String = "",
    val subject: String = "",
    val chapter: String = "",
    val targetDate: String = "",
    val goal: String = "",
    val completed: Boolean = false,
    val priority: String = PlanPriority.MEDIUM.name,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class WhiteboardNote(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val subject: String = "General",
    val strokesJson: String = "[]",
    val aiExplanation: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class UploadedDocument(
    @DocumentId val id: String = "",
    val userId: String = "",
    val fileName: String = "",
    val subject: String = "General",
    val localPath: String = "",
    val extractedText: String = "",
    val summary: String = "",
    val docKind: String = "UPLOADED_PDF",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class StudyRoom(
    @DocumentId val id: String = "",
    val ownerId: String = "",
    val ownerName: String = "",
    val name: String = "",
    val subject: String = "",
    val classLevel: String = "Class 10 CBSE",
    val inviteCode: String = "",
    val description: String = "",
    val memberUids: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class RoomInvite(
    @DocumentId val code: String = "",
    val roomId: String = "",
    val ownerId: String = "",
    val roomName: String = "",
    val subject: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class RoomSharedItem(
    @DocumentId val id: String = "",
    val roomId: String = "",
    val ownerId: String = "",
    val authorName: String = "",
    val memberUids: List<String> = emptyList(),
    val itemType: String = RoomItemType.MESSAGE.name,
    val title: String = "",
    val body: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class GroupQuiz(
    @DocumentId val id: String = "",
    val roomId: String = "",
    val ownerId: String = "",
    val authorName: String = "",
    val memberUids: List<String> = emptyList(),
    val title: String = "",
    val subject: String = "",
    val questionsJson: String = "[]",
    val questionCount: Long = 0L,
    val status: String = "OPEN",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class GroupQuizSubmission(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val memberUids: List<String> = emptyList(),
    val score: Long = 0L,
    val totalQuestions: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null
)

// --- UI / JSON Helper Models ---
data class ChatMessage(
    val id: String,
    val role: String, // "user" or "model"
    val text: String,
    val timestampMs: Long = System.currentTimeMillis()
)

data class Flashcard(
    val front: String,
    val back: String
)

data class QuizQuestion(
    val question: String,
    val options: List<String>,
    val correctIndex: Int,
    val explanation: String,
    val topicTag: String,
    val questionStyle: String = "MCQ"
)

data class StudyPdfContent(
    val title: String,
    val subject: String,
    val classLevel: String,
    val difficulty: String,
    val introduction: String,
    val keyConcepts: List<String>,
    val detailedExplanations: List<SectionItem>,
    val definitions: List<TermDefinition>,
    val formulas: List<String>,
    val examples: List<String>,
    val importantPoints: List<String>,
    val practiceQuestions: List<String>,
    val revisionSummary: String
)

data class SectionItem(
    val heading: String,
    val body: String
)

data class TermDefinition(
    val term: String,
    val definition: String
)

data class PlannedTaskSuggestion(
    val subject: String,
    val chapter: String,
    val targetDate: String,
    val goal: String,
    val priority: String
)

sealed interface AsyncUiState<out T> {
    data object Loading : AsyncUiState<Nothing>
    data class Success<T>(val data: T) : AsyncUiState<T>
    data class Error(val message: String) : AsyncUiState<Nothing>
}
