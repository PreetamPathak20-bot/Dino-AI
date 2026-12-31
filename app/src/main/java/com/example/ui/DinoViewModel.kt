package com.example.ui

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.ai.DinoAiService
import com.example.data.ChatMessage
import com.example.data.DinoRepository
import com.example.data.ExplanationMode
import com.example.data.Flashcard
import com.example.data.JsonCodec
import com.example.data.PlanPriority
import com.example.data.QuizAttempt
import com.example.data.QuizQuestion
import com.example.data.StudyNote
import com.example.data.StudyPdfContent
import com.example.data.StudyPlanTask
import com.example.data.TutorChat
import com.example.data.UploadedDocument
import com.example.data.UserProfile
import com.example.data.WhiteboardNote
import com.example.util.PdfAndFileUtils
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

private const val TAG = "DinoViewModel"

class DinoViewModel(
    private val repository: DinoRepository,
    private val aiService: DinoAiService = DinoAiService()
) : ViewModel() {

    private fun <T> Flow<T>.safeState(initial: T): StateFlow<T> =
        this.catch { error ->
            val fsError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (fsError == null && error is CancellationException) throw error
            Log.e(TAG, "Stream error", fsError ?: error)
            _bannerMessage.value = (fsError ?: error).localizedMessage ?: "Offline or sync error."
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), initial)

    val profile: StateFlow<UserProfile?> = repository.observeProfile().safeState(null)
    val notes: StateFlow<List<StudyNote>> = repository.observeNotes().safeState(emptyList())
    val chats: StateFlow<List<TutorChat>> = repository.observeChats().safeState(emptyList())
    val quizAttempts: StateFlow<List<QuizAttempt>> = repository.observeQuizAttempts().safeState(emptyList())
    val studyPlans: StateFlow<List<StudyPlanTask>> = repository.observeStudyPlans().safeState(emptyList())
    val whiteboards: StateFlow<List<WhiteboardNote>> = repository.observeWhiteboards().safeState(emptyList())
    val documents: StateFlow<List<UploadedDocument>> = repository.observeDocuments().safeState(emptyList())

    private val _bannerMessage = MutableStateFlow<String?>(null)
    val bannerMessage: StateFlow<String?> = _bannerMessage.asStateFlow()

    fun clearBanner() {
        _bannerMessage.value = null
    }

    // --- TUTOR STATE ---
    private val _activeChatId = MutableStateFlow<String?>(null)
    val activeChatId: StateFlow<String?> = _activeChatId.asStateFlow()

    private val _chatMessages = MutableStateFlow<List<ChatMessage>>(emptyList())
    val chatMessages: StateFlow<List<ChatMessage>> = _chatMessages.asStateFlow()

    private val _streamingReply = MutableStateFlow("")
    val streamingReply: StateFlow<String> = _streamingReply.asStateFlow()

    private val _isTutorLoading = MutableStateFlow(false)
    val isTutorLoading: StateFlow<Boolean> = _isTutorLoading.asStateFlow()

    private val _tutorError = MutableStateFlow<String?>(null)
    val tutorError: StateFlow<String?> = _tutorError.asStateFlow()

    private val _selectedSubject = MutableStateFlow("Science")
    val selectedSubject: StateFlow<String> = _selectedSubject.asStateFlow()

    private val _selectedMode = MutableStateFlow(ExplanationMode.STANDARD)
    val selectedMode: StateFlow<ExplanationMode> = _selectedMode.asStateFlow()

    // --- QUIZ STATE ---
    private val _quizQuestions = MutableStateFlow<List<QuizQuestion>>(emptyList())
    val quizQuestions: StateFlow<List<QuizQuestion>> = _quizQuestions.asStateFlow()

    private val _isQuizGenerating = MutableStateFlow(false)
    val isQuizGenerating: StateFlow<Boolean> = _isQuizGenerating.asStateFlow()

    private val _quizError = MutableStateFlow<String?>(null)
    val quizError: StateFlow<String?> = _quizError.asStateFlow()

    private val _quizMeta = MutableStateFlow(Triple("General", "Science", "Standard"))
    val quizMeta: StateFlow<Triple<String, String, String>> = _quizMeta.asStateFlow()

    // --- STUDY PDF STATE ---
    private val _generatedPdfContent = MutableStateFlow<StudyPdfContent?>(null)
    val generatedPdfContent: StateFlow<StudyPdfContent?> = _generatedPdfContent.asStateFlow()

    private val _generatedPdfFile = MutableStateFlow<File?>(null)
    val generatedPdfFile: StateFlow<File?> = _generatedPdfFile.asStateFlow()

    private val _isPdfGenerating = MutableStateFlow(false)
    val isPdfGenerating: StateFlow<Boolean> = _isPdfGenerating.asStateFlow()

    private val _pdfError = MutableStateFlow<String?>(null)
    val pdfError: StateFlow<String?> = _pdfError.asStateFlow()

    private val _offlinePdfFiles = MutableStateFlow<List<File>>(emptyList())
    val offlinePdfFiles: StateFlow<List<File>> = _offlinePdfFiles.asStateFlow()

    // --- DOCUMENT Q&A ---
    private val _docAnswer = MutableStateFlow<String?>(null)
    val docAnswer: StateFlow<String?> = _docAnswer.asStateFlow()

    private val _isDocBusy = MutableStateFlow(false)
    val isDocBusy: StateFlow<Boolean> = _isDocBusy.asStateFlow()

    private val _docError = MutableStateFlow<String?>(null)
    val docError: StateFlow<String?> = _docError.asStateFlow()

    // --- WHITEBOARD AI ---
    private val _whiteboardExplanation = MutableStateFlow<String?>(null)
    val whiteboardExplanation: StateFlow<String?> = _whiteboardExplanation.asStateFlow()

    private val _isWhiteboardBusy = MutableStateFlow(false)
    val isWhiteboardBusy: StateFlow<Boolean> = _isWhiteboardBusy.asStateFlow()

    // --- STUDY PLANNER AI ---
    private val _isPlannerBusy = MutableStateFlow(false)
    val isPlannerBusy: StateFlow<Boolean> = _isPlannerBusy.asStateFlow()

    // --- NOTES AI ---
    private val _isNoteAiBusy = MutableStateFlow(false)
    val isNoteAiBusy: StateFlow<Boolean> = _isNoteAiBusy.asStateFlow()

    init {
        viewModelScope.launch {
            val user = Firebase.auth.currentUser
            if (user != null) {
                repository.ensureProfileInitialized(user.displayName ?: "Student")
            }
        }
    }

    fun refreshOfflinePdfs(context: Context) {
        viewModelScope.launch(Dispatchers.IO) {
            _offlinePdfFiles.value = PdfAndFileUtils.listOfflinePdfs(context)
        }
    }

    fun setSubject(subject: String) {
        _selectedSubject.value = subject
    }

    fun setExplanationMode(mode: ExplanationMode) {
        _selectedMode.value = mode
    }

    fun startNewChat() {
        _activeChatId.value = null
        _chatMessages.value = emptyList()
        _streamingReply.value = ""
        _tutorError.value = null
    }

    fun loadChat(chat: TutorChat) {
        _activeChatId.value = chat.id
        _selectedSubject.value = chat.subject
        _selectedMode.value = ExplanationMode.safeValueOf(chat.explanationMode)
        _chatMessages.value = JsonCodec.decodeMessages(chat.messagesJson)
        _streamingReply.value = ""
        _tutorError.value = null
    }

    fun deleteChat(chatId: String) {
        viewModelScope.launch {
            repository.deleteChat(chatId)
            if (_activeChatId.value == chatId) startNewChat()
        }
    }

    fun sendTutorMessage(text: String, hintOnly: Boolean = false) {
        val trimmed = text.trim()
        if (trimmed.isBlank() || _isTutorLoading.value) return
        val historyBefore = _chatMessages.value
        val userMsg = ChatMessage(UUID.randomUUID().toString(), "user", trimmed)
        _chatMessages.value = historyBefore + userMsg
        _streamingReply.value = ""
        _tutorError.value = null
        _isTutorLoading.value = true

        viewModelScope.launch {
            try {
                var latest = ""
                aiService.streamTutorReply(
                    history = historyBefore,
                    userMessage = trimmed,
                    subject = _selectedSubject.value,
                    mode = _selectedMode.value,
                    profile = profile.value,
                    hintOnly = hintOnly
                ).collect { accumulated ->
                    latest = accumulated
                    _streamingReply.value = accumulated
                }
                val modelMsg = ChatMessage(UUID.randomUUID().toString(), "model", latest)
                val updatedList = _chatMessages.value + modelMsg
                _chatMessages.value = updatedList
                _streamingReply.value = ""

                val title = updatedList.firstOrNull { it.role == "user" }?.text?.take(48) ?: "Study Chat"
                val saveRes = repository.saveChat(
                    chatId = _activeChatId.value,
                    title = title,
                    subject = _selectedSubject.value,
                    mode = _selectedMode.value,
                    messages = updatedList
                )
                saveRes.onSuccess { id -> _activeChatId.value = id }
                repository.recordMeaningfulStudyActivity(minutesAdded = 5L)
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Tutor timeout", e)
                _tutorError.value = "Dino AI took too long to respond. Please retry."
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Tutor error", e)
                _tutorError.value = e.localizedMessage ?: "Failed to get AI response."
            } finally {
                _isTutorLoading.value = false
            }
        }
    }

    fun regenerateLastReply() {
        val list = _chatMessages.value
        val lastUserIdx = list.indexOfLast { it.role == "user" }
        if (lastUserIdx == -1) return
        val lastUserMsg = list[lastUserIdx].text
        _chatMessages.value = list.take(lastUserIdx)
        sendTutorMessage(lastUserMsg)
    }

    fun saveExplanationAsNote(title: String, content: String, subject: String) {
        viewModelScope.launch {
            val res = repository.saveNote(
                title = title.ifBlank { "AI Tutor Note" },
                subject = subject,
                chapter = "Saved from Tutor",
                content = content
            )
            _bannerMessage.value = if (res.isSuccess) "Saved to Notes (cached offline)!"
            else res.exceptionOrNull()?.localizedMessage ?: "Could not save note."
        }
    }

    // --- QUIZ ---
    fun generatePracticeTest(
        subject: String,
        classLevel: String,
        topic: String,
        difficulty: String,
        count: Int,
        groundingText: String? = null
    ) {
        if (topic.isBlank() || _isQuizGenerating.value) return
        _isQuizGenerating.value = true
        _quizError.value = null
        _quizQuestions.value = emptyList()
        _quizMeta.value = Triple(topic, subject, difficulty)
        viewModelScope.launch {
            try {
                val generated = aiService.generateCbseQuiz(
                    subject = subject,
                    classLevel = classLevel,
                    topic = topic,
                    difficulty = difficulty,
                    questionCount = count,
                    groundingText = groundingText
                )
                if (generated.isEmpty()) {
                    _quizError.value = "Could not generate valid questions. Try again."
                } else {
                    _quizQuestions.value = generated
                }
            } catch (e: TimeoutCancellationException) {
                _quizError.value = "Test generation timed out. Please retry."
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Quiz generation failed", e)
                _quizError.value = e.localizedMessage ?: "Failed to generate test."
            } finally {
                _isQuizGenerating.value = false
            }
        }
    }

    fun clearActiveQuiz() {
        _quizQuestions.value = emptyList()
        _quizError.value = null
    }

    fun recordQuizAttempt(
        topic: String,
        subject: String,
        classLevel: String,
        difficulty: String,
        score: Int,
        total: Int,
        weakTopics: List<String>,
        durationSeconds: Int
    ) {
        viewModelScope.launch {
            repository.saveQuizAttempt(
                topic = topic,
                subject = subject,
                classLevel = classLevel,
                difficulty = difficulty,
                score = score,
                totalQuestions = total,
                weakTopics = weakTopics,
                durationSeconds = durationSeconds
            )
            repository.recordMeaningfulStudyActivity(minutesAdded = maxOf(5L, durationSeconds / 60L))
            _bannerMessage.value = "Test submitted! Score: $score/$total saved to Progress."
        }
    }

    // --- STUDY PDF ---
    fun generateStudyPdf(
        context: Context,
        subject: String,
        classLevel: String,
        chapter: String,
        difficulty: String,
        style: String
    ) {
        if (chapter.isBlank() || _isPdfGenerating.value) return
        _isPdfGenerating.value = true
        _pdfError.value = null
        _generatedPdfFile.value = null
        viewModelScope.launch {
            try {
                val content = aiService.generateStudyPdf(subject, classLevel, chapter, difficulty, style)
                _generatedPdfContent.value = content
                val file = withContext(Dispatchers.IO) {
                    PdfAndFileUtils.generateRealStudyPdf(context, content)
                }
                _generatedPdfFile.value = file
                _offlinePdfFiles.value = withContext(Dispatchers.IO) {
                    PdfAndFileUtils.listOfflinePdfs(context)
                }
                repository.saveDocument(
                    fileName = file.name,
                    subject = subject,
                    localPath = file.absolutePath,
                    extractedText = content.introduction + "\n" + content.revisionSummary,
                    summary = content.revisionSummary,
                    docKind = "GENERATED_PDF"
                )
                repository.recordMeaningfulStudyActivity(minutesAdded = 8L)
                _bannerMessage.value = "PDF ready & cached offline!"
            } catch (e: TimeoutCancellationException) {
                _pdfError.value = "PDF generation timed out. Please retry."
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Study PDF generation failed", e)
                _pdfError.value = e.localizedMessage ?: "Failed to generate PDF."
            } finally {
                _isPdfGenerating.value = false
            }
        }
    }

    fun exportEditedPdf(context: Context, edited: StudyPdfContent) {
        viewModelScope.launch {
            try {
                _generatedPdfContent.value = edited
                val file = withContext(Dispatchers.IO) {
                    PdfAndFileUtils.generateRealStudyPdf(context, edited)
                }
                _generatedPdfFile.value = file
                _offlinePdfFiles.value = withContext(Dispatchers.IO) {
                    PdfAndFileUtils.listOfflinePdfs(context)
                }
                _bannerMessage.value = "Updated PDF saved offline!"
            } catch (e: Exception) {
                _pdfError.value = e.localizedMessage ?: "Failed to rebuild PDF."
            }
        }
    }

    // --- UPLOADED PDF / NCERT LEARNING ---
    fun importDocument(context: Context, uri: Uri, displayName: String, subject: String) {
        _isDocBusy.value = true
        _docError.value = null
        viewModelScope.launch {
            try {
                val (file, extracted) = withContext(Dispatchers.IO) {
                    PdfAndFileUtils.copyAndExtractDocument(context, uri, displayName)
                }
                val summary = if (extracted.length < 40) {
                    "This PDF appears to be scanned/image-only or encrypted. No readable text could be extracted."
                } else {
                    ""
                }
                repository.saveDocument(
                    fileName = displayName,
                    subject = subject,
                    localPath = file.absolutePath,
                    extractedText = extracted,
                    summary = summary,
                    docKind = "UPLOADED_PDF"
                )
                _offlinePdfFiles.value = withContext(Dispatchers.IO) {
                    PdfAndFileUtils.listOfflinePdfs(context)
                }
                if (extracted.length < 40) {
                    _docError.value = "Scanned or unreadable PDF detected. Upload a text-based PDF or .txt file for AI Q&A."
                } else {
                    _bannerMessage.value = "Document cached offline & ready for AI Q&A!"
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Import failed", e)
                _docError.value = e.localizedMessage ?: "Failed to import document."
            } finally {
                _isDocBusy.value = false
            }
        }
    }

    fun askAboutDocument(doc: UploadedDocument, question: String) {
        if (doc.extractedText.length < 30) {
            _docError.value = "No extractable text found in this document (may be scanned/image-only)."
            return
        }
        _isDocBusy.value = true
        _docError.value = null
        _docAnswer.value = null
        viewModelScope.launch {
            try {
                _docAnswer.value = aiService.answerFromDocument(doc.fileName, doc.extractedText, question)
                repository.recordMeaningfulStudyActivity(minutesAdded = 5L)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _docError.value = e.localizedMessage ?: "Could not answer from document."
            } finally {
                _isDocBusy.value = false
            }
        }
    }

    fun deleteDocument(doc: UploadedDocument) {
        viewModelScope.launch {
            repository.deleteDocument(doc.id)
            withContext(Dispatchers.IO) {
                if (doc.localPath.isNotBlank()) runCatching { File(doc.localPath).delete() }
            }
        }
    }

    // --- NOTES & FLASHCARDS ---
    fun saveNote(
        existingId: String?,
        title: String,
        subject: String,
        chapter: String,
        content: String,
        summary: String,
        formulas: String,
        flashcardsJson: String
    ) {
        viewModelScope.launch {
            val res = repository.saveNote(
                existingId, title, subject, chapter, content, summary, formulas, flashcardsJson
            )
            _bannerMessage.value = if (res.isSuccess) "Note saved & cached offline!"
            else res.exceptionOrNull()?.localizedMessage ?: "Failed to save note."
        }
    }

    fun deleteNote(noteId: String) {
        viewModelScope.launch { repository.deleteNote(noteId) }
    }

    fun generateFlashcardsForNote(note: StudyNote, onResult: (String, List<Flashcard>) -> Unit) {
        if (_isNoteAiBusy.value) return
        _isNoteAiBusy.value = true
        viewModelScope.launch {
            try {
                val (summary, cards) = aiService.generateSummaryAndFlashcards(note.title, note.content)
                repository.saveNote(
                    existingId = note.id,
                    title = note.title,
                    subject = note.subject,
                    chapter = note.chapter,
                    content = note.content,
                    summary = summary,
                    formulas = note.formulas,
                    flashcardsJson = JsonCodec.encodeFlashcards(cards)
                )
                onResult(summary, cards)
                _bannerMessage.value = "Generated ${cards.size} flashcards (available offline)!"
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _bannerMessage.value = e.localizedMessage ?: "Could not generate flashcards."
            } finally {
                _isNoteAiBusy.value = false
            }
        }
    }

    // --- WHITEBOARD ---
    fun explainWhiteboard(conceptPrompt: String, subject: String, bitmap: Bitmap?) {
        if (_isWhiteboardBusy.value) return
        _isWhiteboardBusy.value = true
        _whiteboardExplanation.value = null
        viewModelScope.launch {
            try {
                _whiteboardExplanation.value = aiService.explainWhiteboard(
                    conceptPrompt = conceptPrompt,
                    subject = subject,
                    classLevel = profile.value?.classLevel ?: "Class 10 CBSE",
                    bitmap = bitmap
                )
                repository.recordMeaningfulStudyActivity(minutesAdded = 4L)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _whiteboardExplanation.value = "Error: ${e.localizedMessage ?: "Could not explain whiteboard."}"
            } finally {
                _isWhiteboardBusy.value = false
            }
        }
    }

    fun saveWhiteboard(title: String, subject: String, strokesJson: String, explanation: String) {
        viewModelScope.launch {
            val res = repository.saveWhiteboard(title, subject, strokesJson, explanation)
            _bannerMessage.value = if (res.isSuccess) "Whiteboard saved!"
            else res.exceptionOrNull()?.localizedMessage ?: "Could not save whiteboard."
        }
    }

    // --- STUDY PLANNER ---
    fun addPlanTask(subject: String, chapter: String, targetDate: String, goal: String, priority: PlanPriority) {
        viewModelScope.launch {
            val res = repository.addStudyPlanTask(subject, chapter, targetDate, goal, priority)
            if (res.isFailure) _bannerMessage.value = res.exceptionOrNull()?.localizedMessage
        }
    }

    fun togglePlanTask(task: StudyPlanTask) {
        viewModelScope.launch {
            repository.toggleStudyPlanTask(task.id, !task.completed)
            if (!task.completed) repository.recordMeaningfulStudyActivity(minutesAdded = 10L)
        }
    }

    fun reschedulePlanTask(taskId: String, newDate: String) {
        viewModelScope.launch { repository.rescheduleStudyPlanTask(taskId, newDate) }
    }

    fun deletePlanTask(taskId: String) {
        viewModelScope.launch { repository.deleteStudyPlanTask(taskId) }
    }

    fun generateAiStudyPlan() {
        if (_isPlannerBusy.value) return
        _isPlannerBusy.value = true
        viewModelScope.launch {
            try {
                val p = profile.value
                val weak = quizAttempts.value.flatMap { it.weakTopics }.distinct().take(6)
                val today = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
                val suggestions = aiService.generateStudyPlan(
                    classLevel = p?.classLevel ?: "Class 10 CBSE",
                    subjects = p?.subjects ?: listOf("Mathematics", "Science"),
                    weakTopics = weak,
                    goalText = p?.learningGoals.orEmpty(),
                    startDate = today
                )
                suggestions.forEach { s ->
                    repository.addStudyPlanTask(
                        s.subject, s.chapter, s.targetDate, s.goal, PlanPriority.safeValueOf(s.priority)
                    )
                }
                _bannerMessage.value = "Created ${suggestions.size} AI study tasks!"
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _bannerMessage.value = e.localizedMessage ?: "Could not generate study plan."
            } finally {
                _isPlannerBusy.value = false
            }
        }
    }

    // --- SETTINGS & MEMORY ---
    fun updatePreferences(
        displayName: String,
        classLevel: String,
        mode: ExplanationMode,
        subjects: List<String>,
        goals: String,
        dailyGoalMinutes: Long,
        darkTheme: Boolean,
        remindersEnabled: Boolean
    ) {
        viewModelScope.launch {
            val res = repository.updateProfilePreferences(
                displayName, classLevel, mode, subjects, goals, dailyGoalMinutes, darkTheme, remindersEnabled
            )
            _bannerMessage.value = if (res.isSuccess) "Preferences updated!"
            else res.exceptionOrNull()?.localizedMessage ?: "Could not save preferences."
        }
    }

    fun clearLearningMemory() {
        viewModelScope.launch {
            val res = repository.clearLearningMemory()
            _bannerMessage.value = if (res.isSuccess) "Learning memory cleared."
            else res.exceptionOrNull()?.localizedMessage ?: "Failed to clear memory."
        }
    }
}
