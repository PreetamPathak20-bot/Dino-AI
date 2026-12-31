package com.example.ui

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.ai.DinoAiService
import com.example.data.GroupQuiz
import com.example.data.GroupQuizSubmission
import com.example.data.RoomItemType
import com.example.data.RoomSharedItem
import com.example.data.StudyNote
import com.example.data.StudyRoom
import com.example.data.StudyRoomRepository
import com.example.data.WhiteboardNote
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

private const val TAG = "StudyRoomsVM"

@OptIn(ExperimentalCoroutinesApi::class)
class StudyRoomsViewModel(
    private val roomRepository: StudyRoomRepository,
    private val aiService: DinoAiService = DinoAiService()
) : ViewModel() {

    private fun <T> Flow<T>.safeState(initial: T): StateFlow<T> =
        this.catch { error ->
            val fsError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (fsError == null && error is CancellationException) throw error
            Log.e(TAG, "Rooms stream error", fsError ?: error)
            _statusMessage.value = (fsError ?: error).localizedMessage ?: "Room sync error."
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), initial)

    val myRooms: StateFlow<List<StudyRoom>> = roomRepository.observeMyRooms().safeState(emptyList())

    private val _selectedRoomId = MutableStateFlow<String?>(null)
    val selectedRoomId: StateFlow<String?> = _selectedRoomId.asStateFlow()

    val sharedItems: StateFlow<List<RoomSharedItem>> = _selectedRoomId
        .flatMapLatest { id ->
            if (id.isNullOrBlank()) flowOf(emptyList())
            else roomRepository.observeSharedItems(id)
        }
        .safeState(emptyList())

    val groupQuizzes: StateFlow<List<GroupQuiz>> = _selectedRoomId
        .flatMapLatest { id ->
            if (id.isNullOrBlank()) flowOf(emptyList())
            else roomRepository.observeGroupQuizzes(id)
        }
        .safeState(emptyList())

    private val _activeQuizId = MutableStateFlow<String?>(null)
    val activeQuizId: StateFlow<String?> = _activeQuizId.asStateFlow()

    val activeQuizSubmissions: StateFlow<List<GroupQuizSubmission>> = _selectedRoomId
        .flatMapLatest { roomId ->
            _activeQuizId.flatMapLatest { quizId ->
                if (roomId.isNullOrBlank() || quizId.isNullOrBlank()) flowOf(emptyList())
                else roomRepository.observeQuizSubmissions(roomId, quizId)
            }
        }
        .safeState(emptyList())

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    fun clearStatus() {
        _statusMessage.value = null
    }

    fun selectRoom(roomId: String?) {
        _selectedRoomId.value = roomId
        _activeQuizId.value = null
    }

    fun selectGroupQuiz(quizId: String?) {
        _activeQuizId.value = quizId
    }

    fun createRoom(name: String, subject: String, classLevel: String, description: String, ownerName: String) {
        if (name.trim().length < 2 || _isBusy.value) {
            _statusMessage.value = "Room name must be at least 2 characters."
            return
        }
        _isBusy.value = true
        viewModelScope.launch {
            try {
                val res = roomRepository.createRoom(name, subject, classLevel, description, ownerName)
                res.onSuccess { created ->
                    _selectedRoomId.value = created.id
                    _statusMessage.value = "Room created! Invite code: ${created.inviteCode}"
                }.onFailure { err ->
                    _statusMessage.value = err.localizedMessage ?: "Failed to create room."
                }
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun joinRoomByCode(code: String) {
        if (code.isBlank() || _isBusy.value) return
        _isBusy.value = true
        viewModelScope.launch {
            try {
                val res = roomRepository.joinRoomByCode(code)
                res.onSuccess { roomId ->
                    _selectedRoomId.value = roomId
                    _statusMessage.value = "Joined study room!"
                }.onFailure { err ->
                    _statusMessage.value = err.localizedMessage ?: "Could not join room."
                }
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun leaveOrDeleteRoom(room: StudyRoom, currentUid: String) {
        viewModelScope.launch {
            val res = if (room.ownerId == currentUid) {
                roomRepository.deleteRoom(room)
            } else {
                roomRepository.leaveRoom(room)
            }
            res.onSuccess {
                _selectedRoomId.value = null
                _statusMessage.value = if (room.ownerId == currentUid) "Room deleted." else "Left room."
            }.onFailure { err ->
                _statusMessage.value = err.localizedMessage ?: "Action failed."
            }
        }
    }

    fun shareMessage(room: StudyRoom, authorName: String, message: String) {
        if (message.isBlank()) return
        viewModelScope.launch {
            val res = roomRepository.shareItemToRoom(room, authorName, RoomItemType.MESSAGE, "Study Note", message)
            if (res.isFailure) _statusMessage.value = res.exceptionOrNull()?.localizedMessage
        }
    }

    fun shareNote(room: StudyRoom, authorName: String, note: StudyNote) {
        viewModelScope.launch {
            val body = buildString {
                append(note.content)
                if (note.summary.isNotBlank()) append("\n\nSummary:\n${note.summary}")
                if (note.formulas.isNotBlank()) append("\n\nFormulas:\n${note.formulas}")
            }
            val res = roomRepository.shareItemToRoom(room, authorName, RoomItemType.NOTE, note.title, body)
            _statusMessage.value = if (res.isSuccess) "Shared note '${note.title}' to room!"
            else res.exceptionOrNull()?.localizedMessage ?: "Could not share note."
        }
    }

    fun shareWhiteboard(room: StudyRoom, authorName: String, board: WhiteboardNote) {
        viewModelScope.launch {
            val body = board.aiExplanation.ifBlank { "Interactive whiteboard snapshot (${board.subject})" }
            val res = roomRepository.shareItemToRoom(room, authorName, RoomItemType.WHITEBOARD, board.title, body)
            _statusMessage.value = if (res.isSuccess) "Shared whiteboard '${board.title}' to room!"
            else res.exceptionOrNull()?.localizedMessage ?: "Could not share whiteboard."
        }
    }

    fun createAiGroupQuiz(room: StudyRoom, authorName: String, topic: String, questionCount: Int) {
        if (topic.isBlank() || _isBusy.value) return
        _isBusy.value = true
        viewModelScope.launch {
            try {
                val questions = aiService.generateCbseQuiz(
                    subject = room.subject,
                    classLevel = room.classLevel,
                    topic = topic,
                    difficulty = "Standard",
                    questionCount = questionCount.coerceIn(3, 10)
                )
                if (questions.isEmpty()) {
                    _statusMessage.value = "Could not generate group quiz."
                } else {
                    val res = roomRepository.publishGroupQuiz(
                        room = room,
                        authorName = authorName,
                        title = "$topic (${questions.size} Qs)",
                        subject = room.subject,
                        questions = questions
                    )
                    _statusMessage.value = if (res.isSuccess) "Published AI group test!"
                    else res.exceptionOrNull()?.localizedMessage ?: "Could not publish group test."
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _statusMessage.value = e.localizedMessage ?: "Failed to generate group quiz."
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun submitGroupQuizScore(room: StudyRoom, quizId: String, displayName: String, score: Int, total: Int) {
        viewModelScope.launch {
            val res = roomRepository.submitGroupQuizScore(room, quizId, displayName, score, total)
            _statusMessage.value = if (res.isSuccess) "Score submitted to room leaderboard!"
            else res.exceptionOrNull()?.localizedMessage ?: "Could not submit score."
        }
    }
}
