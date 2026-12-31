package com.example.ui.screens

import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Draw
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Leaderboard
import androidx.compose.material.icons.rounded.Login
import androidx.compose.material.icons.rounded.Quiz
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.StickyNote2
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.GroupQuiz
import com.example.data.GroupQuizSubmission
import com.example.data.JsonCodec
import com.example.data.RoomItemType
import com.example.data.RoomSharedItem
import com.example.data.StudyNote
import com.example.data.StudyRoom
import com.example.data.WhiteboardNote
import com.example.ui.components.EmptyStatePanel
import com.example.ui.theme.MintSuccess

@Composable
fun StudyRoomsScreen(
    currentUid: String,
    displayName: String,
    classLevel: String,
    rooms: List<StudyRoom>,
    selectedRoomId: String?,
    sharedItems: List<RoomSharedItem>,
    groupQuizzes: List<GroupQuiz>,
    activeQuizId: String?,
    submissions: List<GroupQuizSubmission>,
    savedNotes: List<StudyNote>,
    savedWhiteboards: List<WhiteboardNote>,
    isBusy: Boolean,
    statusMessage: String?,
    pendingJoinCode: String?,
    onClearPendingJoinCode: () -> Unit,
    onSelectRoom: (String?) -> Unit,
    onCreateRoom: (name: String, subject: String, classLevel: String, desc: String) -> Unit,
    onJoinRoom: (code: String) -> Unit,
    onLeaveOrDelete: (StudyRoom) -> Unit,
    onShareMessage: (StudyRoom, String) -> Unit,
    onShareNote: (StudyRoom, StudyNote) -> Unit,
    onShareWhiteboard: (StudyRoom, WhiteboardNote) -> Unit,
    onCreateGroupQuiz: (StudyRoom, String, Int) -> Unit,
    onSelectGroupQuiz: (String?) -> Unit,
    onSubmitGroupQuizScore: (StudyRoom, String, Int, Int) -> Unit
) {
    val context = LocalContext.current
    var showCreateDialog by remember { mutableStateOf(false) }
    var showJoinDialog by remember { mutableStateOf(false) }
    var joinCodeInput by remember { mutableStateOf("") }

    LaunchedEffect(pendingJoinCode) {
        if (!pendingJoinCode.isNullOrBlank()) {
            joinCodeInput = pendingJoinCode
            showJoinDialog = true
            onClearPendingJoinCode()
        }
    }

    val selectedRoom = rooms.firstOrNull { it.id == selectedRoomId }

    if (selectedRoom == null) {
        val previewRooms = if (LocalInspectionMode.current) {
            painterResource(R.drawable.img_study_rooms_1798730253990)
        } else null

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Text("Study Rooms", style = MaterialTheme.typography.headlineMedium)
                Text(
                    "Collaborate privately with peers: share notes, whiteboards & AI group tests.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            item {
                AsyncImage(
                    model = R.drawable.img_study_rooms_1798730253990,
                    contentDescription = "Collaborative study rooms artwork",
                    placeholder = previewRooms,
                    error = previewRooms,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(16f / 7f)
                        .clip(RoundedCornerShape(20.dp))
                )
            }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    Button(
                        onClick = { showCreateDialog = true },
                        modifier = Modifier.weight(1f).height(48.dp).testTag("create_room_button")
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Create Room")
                    }
                    OutlinedButton(
                        onClick = { showJoinDialog = true },
                        modifier = Modifier.weight(1f).height(48.dp).testTag("join_room_button")
                    ) {
                        Icon(Icons.Rounded.Login, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Join via Code")
                    }
                }
            }
            if (!statusMessage.isNullOrBlank()) {
                item {
                    Text(statusMessage, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                }
            }
            if (rooms.isEmpty()) {
                item {
                    EmptyStatePanel(
                        icon = Icons.Rounded.Groups,
                        title = "No study rooms yet",
                        description = "Create a private study room and share the invite link with classmates."
                    )
                }
            } else {
                items(rooms, key = { it.id }) { room ->
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surface,
                        tonalElevation = 2.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSelectRoom(room.id) }
                    ) {
                        Row(
                            modifier = Modifier.padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                Icons.Rounded.Groups,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(32.dp)
                            )
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(room.name, style = MaterialTheme.typography.titleMedium)
                                Text(
                                    "${room.subject} • ${room.classLevel} • ${room.memberUids.size} peer(s)",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    "Code: ${room.inviteCode}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            IconButton(
                                onClick = {
                                    val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                        type = "text/plain"
                                        putExtra(
                                            Intent.EXTRA_TEXT,
                                            "Join my Dino AI Study Room '${room.name}' (${room.subject})!\n" +
                                                "Invite code: ${room.inviteCode}\nLink: dinoai://room/${room.inviteCode}"
                                        )
                                    }
                                    context.startActivity(Intent.createChooser(shareIntent, "Invite Peers"))
                                }
                            ) {
                                Icon(Icons.Rounded.Share, contentDescription = "Share invite link")
                            }
                        }
                    }
                }
            }
        }
    } else {
        BackHandler { onSelectRoom(null) }
        RoomDetailView(
            room = selectedRoom,
            currentUid = currentUid,
            displayName = displayName,
            sharedItems = sharedItems,
            groupQuizzes = groupQuizzes,
            activeQuizId = activeQuizId,
            submissions = submissions,
            savedNotes = savedNotes,
            savedWhiteboards = savedWhiteboards,
            isBusy = isBusy,
            statusMessage = statusMessage,
            onBack = { onSelectRoom(null) },
            onLeaveOrDelete = { onLeaveOrDelete(selectedRoom) },
            onShareMessage = { msg -> onShareMessage(selectedRoom, msg) },
            onShareNote = { n -> onShareNote(selectedRoom, n) },
            onShareWhiteboard = { b -> onShareWhiteboard(selectedRoom, b) },
            onCreateGroupQuiz = { t, c -> onCreateGroupQuiz(selectedRoom, t, c) },
            onSelectGroupQuiz = onSelectGroupQuiz,
            onSubmitScore = { qid, s, tot -> onSubmitGroupQuizScore(selectedRoom, qid, s, tot) }
        )
    }

    if (showCreateDialog) {
        var rName by remember { mutableStateOf("") }
        var rSubject by remember { mutableStateOf("Mathematics") }
        var rDesc by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showCreateDialog = false },
            title = { Text("Create Private Study Room") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(value = rName, onValueChange = { rName = it }, label = { Text("Room Name") }, singleLine = true)
                    OutlinedTextField(value = rSubject, onValueChange = { rSubject = it }, label = { Text("Subject") }, singleLine = true)
                    OutlinedTextField(value = rDesc, onValueChange = { rDesc = it }, label = { Text("Study Goal / Description") })
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onCreateRoom(rName, rSubject, classLevel, rDesc)
                        showCreateDialog = false
                    },
                    enabled = rName.trim().length >= 2
                ) { Text("Create") }
            },
            dismissButton = { TextButton(onClick = { showCreateDialog = false }) { Text("Cancel") } }
        )
    }

    if (showJoinDialog) {
        AlertDialog(
            onDismissRequest = { showJoinDialog = false },
            title = { Text("Join Study Room") },
            text = {
                OutlinedTextField(
                    value = joinCodeInput,
                    onValueChange = { joinCodeInput = it },
                    label = { Text("Invite Code or Link") },
                    placeholder = { Text("e.g., DINO7X or dinoai://room/...") },
                    singleLine = true
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onJoinRoom(joinCodeInput)
                        joinCodeInput = ""
                        showJoinDialog = false
                    },
                    enabled = joinCodeInput.trim().length >= 4
                ) { Text("Join") }
            },
            dismissButton = { TextButton(onClick = { showJoinDialog = false }) { Text("Cancel") } }
        )
    }
}

@Composable
private fun RoomDetailView(
    room: StudyRoom,
    currentUid: String,
    displayName: String,
    sharedItems: List<RoomSharedItem>,
    groupQuizzes: List<GroupQuiz>,
    activeQuizId: String?,
    submissions: List<GroupQuizSubmission>,
    savedNotes: List<StudyNote>,
    savedWhiteboards: List<WhiteboardNote>,
    isBusy: Boolean,
    statusMessage: String?,
    onBack: () -> Unit,
    onLeaveOrDelete: () -> Unit,
    onShareMessage: (String) -> Unit,
    onShareNote: (StudyNote) -> Unit,
    onShareWhiteboard: (WhiteboardNote) -> Unit,
    onCreateGroupQuiz: (String, Int) -> Unit,
    onSelectGroupQuiz: (String?) -> Unit,
    onSubmitScore: (String, Int, Int) -> Unit
) {
    val context = LocalContext.current
    var activeTab by remember { mutableIntStateOf(0) } // 0=Feed, 1=Group Tests
    var messageDraft by remember { mutableStateOf("") }
    var showSharePicker by remember { mutableStateOf<String?>(null) }
    var quizTopic by remember { mutableStateOf("") }

    val activeQuiz = groupQuizzes.firstOrNull { it.id == activeQuizId }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back to rooms") }
            Column(modifier = Modifier.weight(1f)) {
                Text(room.name, style = MaterialTheme.typography.titleLarge)
                Text(
                    "Code: ${room.inviteCode} • ${room.memberUids.size} peer(s)",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            IconButton(onClick = {
                val intent = Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(
                        Intent.EXTRA_TEXT,
                        "Join my Dino AI Study Room '${room.name}'!\nCode: ${room.inviteCode}\nLink: dinoai://room/${room.inviteCode}"
                    )
                }
                context.startActivity(Intent.createChooser(intent, "Share Room Invite"))
            }) { Icon(Icons.Rounded.Share, contentDescription = "Share room link") }
            IconButton(onClick = onLeaveOrDelete) {
                Icon(
                    Icons.Rounded.DeleteOutline,
                    contentDescription = if (room.ownerId == currentUid) "Delete room" else "Leave room"
                )
            }
        }

        Row(modifier = Modifier.padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(selected = activeTab == 0, onClick = { activeTab = 0 }, label = { Text("Shared Feed") })
            FilterChip(selected = activeTab == 1, onClick = { activeTab = 1 }, label = { Text("Group Tests (${groupQuizzes.size})") })
        }

        if (!statusMessage.isNullOrBlank()) {
            Text(
                statusMessage,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
            )
        }

        if (activeTab == 0) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(onClick = { showSharePicker = "NOTE" }, modifier = Modifier.weight(1f).height(48.dp)) {
                    Icon(Icons.Rounded.StickyNote2, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Share Note")
                }
                OutlinedButton(onClick = { showSharePicker = "BOARD" }, modifier = Modifier.weight(1f).height(48.dp)) {
                    Icon(Icons.Rounded.Draw, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Share Board")
                }
            }
            LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (sharedItems.isEmpty()) {
                    item {
                        EmptyStatePanel(
                            icon = Icons.Rounded.StickyNote2,
                            title = "Room feed is empty",
                            description = "Share a saved note, whiteboard sketch explanation, or message."
                        )
                    }
                } else {
                    items(sharedItems, key = { it.id }) { item ->
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surface,
                            tonalElevation = 1.dp,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(
                                    "${RoomItemType.safeValueOf(item.itemType).label} • ${item.authorName}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Text(item.title, style = MaterialTheme.typography.titleSmall)
                                Text(item.body, style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                    }
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth().padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = messageDraft,
                    onValueChange = { messageDraft = it },
                    placeholder = { Text("Share an update with peers...") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                IconButton(
                    onClick = {
                        onShareMessage(messageDraft)
                        messageDraft = ""
                    },
                    enabled = messageDraft.isNotBlank()
                ) {
                    Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = "Send to room", tint = MaterialTheme.colorScheme.primary)
                }
            }
        } else {
            if (activeQuiz == null) {
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    item {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surface,
                            tonalElevation = 2.dp,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text("Generate AI Group Test", style = MaterialTheme.typography.titleSmall)
                                OutlinedTextField(
                                    value = quizTopic,
                                    onValueChange = { quizTopic = it },
                                    label = { Text("Topic (${room.subject})") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                Button(
                                    onClick = {
                                        onCreateGroupQuiz(quizTopic.trim(), 5)
                                        quizTopic = ""
                                    },
                                    enabled = quizTopic.isNotBlank() && !isBusy,
                                    modifier = Modifier.fillMaxWidth().height(48.dp)
                                ) {
                                    if (isBusy) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
                                    else Text("Publish 5-Q Group Test")
                                }
                            }
                        }
                    }
                    if (groupQuizzes.isEmpty()) {
                        item {
                            EmptyStatePanel(
                                icon = Icons.Rounded.Quiz,
                                title = "No group practice tests yet",
                                description = "Generate an AI test above so everyone in this room can compete."
                            )
                        }
                    } else {
                        items(groupQuizzes, key = { it.id }) { qz ->
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = MaterialTheme.colorScheme.surface,
                                modifier = Modifier.fillMaxWidth().clickable { onSelectGroupQuiz(qz.id) }
                            ) {
                                Row(
                                    modifier = Modifier.padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(Icons.Rounded.Leaderboard, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                                    Spacer(Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(qz.title, style = MaterialTheme.typography.titleSmall)
                                        Text("By ${qz.authorName} • ${qz.questionCount} questions", style = MaterialTheme.typography.bodySmall)
                                    }
                                    Text("Open", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                                }
                            }
                        }
                    }
                }
            } else {
                GroupQuizRunnerPanel(
                    quiz = activeQuiz,
                    submissions = submissions,
                    onBack = { onSelectGroupQuiz(null) },
                    onSubmit = { score, total -> onSubmitScore(activeQuiz.id, score, total) }
                )
            }
        }
    }

    if (showSharePicker == "NOTE") {
        AlertDialog(
            onDismissRequest = { showSharePicker = null },
            title = { Text("Share a Saved Note") },
            text = {
                if (savedNotes.isEmpty()) Text("You haven't saved any notes yet.")
                else LazyColumn(modifier = Modifier.height(220.dp)) {
                    items(savedNotes, key = { it.id }) { n ->
                        Text(
                            "${n.title} (${n.subject})",
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    onShareNote(n)
                                    showSharePicker = null
                                }
                                .padding(vertical = 10.dp)
                        )
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showSharePicker = null }) { Text("Close") } }
        )
    }
    if (showSharePicker == "BOARD") {
        AlertDialog(
            onDismissRequest = { showSharePicker = null },
            title = { Text("Share a Whiteboard Session") },
            text = {
                if (savedWhiteboards.isEmpty()) Text("You haven't saved any whiteboards yet.")
                else LazyColumn(modifier = Modifier.height(220.dp)) {
                    items(savedWhiteboards, key = { it.id }) { b ->
                        Text(
                            "${b.title} (${b.subject})",
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    onShareWhiteboard(b)
                                    showSharePicker = null
                                }
                                .padding(vertical = 10.dp)
                        )
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showSharePicker = null }) { Text("Close") } }
        )
    }
}

@Composable
private fun GroupQuizRunnerPanel(
    quiz: GroupQuiz,
    submissions: List<GroupQuizSubmission>,
    onBack: () -> Unit,
    onSubmit: (Int, Int) -> Unit
) {
    val questions = remember(quiz.questionsJson) { JsonCodec.decodeQuizQuestions(quiz.questionsJson) }
    val picks = remember(quiz.id) { mutableStateMapOf<Int, Int>() }
    var submitted by remember(quiz.id) { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back") }
                Text(quiz.title, style = MaterialTheme.typography.titleLarge)
            }
        }
        item {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.secondaryContainer,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text("Live Room Leaderboard", style = MaterialTheme.typography.titleSmall)
                    if (submissions.isEmpty()) {
                        Text("Be the first to submit!", style = MaterialTheme.typography.bodySmall)
                    } else {
                        submissions.forEachIndexed { idx, sub ->
                            Text(
                                "#${idx + 1}  ${sub.displayName} — ${sub.score}/${sub.totalQuestions}",
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                    }
                }
            }
        }
        questions.forEachIndexed { qIdx, q ->
            item {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Q${qIdx + 1}. ${q.question}", style = MaterialTheme.typography.titleSmall)
                        q.options.forEachIndexed { oIdx, opt ->
                            val picked = picks[qIdx] == oIdx
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = if (picked) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                                border = if (submitted && oIdx == q.correctIndex) BorderStroke(1.5.dp, MintSuccess) else null,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable(enabled = !submitted) { picks[qIdx] = oIdx }
                            ) {
                                Text(
                                    "${'A' + oIdx}. $opt",
                                    modifier = Modifier.padding(10.dp),
                                    style = MaterialTheme.typography.bodyMedium
                                )
                            }
                        }
                    }
                }
            }
        }
        if (!submitted) {
            item {
                Button(
                    onClick = {
                        submitted = true
                        val score = questions.indices.count { picks[it] == questions[it].correctIndex }
                        onSubmit(score, questions.size)
                    },
                    modifier = Modifier.fillMaxWidth().height(50.dp)
                ) { Text("Submit & Join Leaderboard") }
            }
        }
    }
}
