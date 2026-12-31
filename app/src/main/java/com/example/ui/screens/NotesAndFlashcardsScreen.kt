package com.example.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.StickyNote2
import androidx.compose.material.icons.rounded.Style
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.data.Flashcard
import com.example.data.JsonCodec
import com.example.data.StudyNote
import com.example.ui.components.EmptyStatePanel

@Composable
fun NotesAndFlashcardsScreen(
    notes: List<StudyNote>,
    isAiBusy: Boolean,
    onSaveNote: (existingId: String?, title: String, subject: String, chapter: String, content: String, summary: String, formulas: String, flashcardsJson: String) -> Unit,
    onDeleteNote: (String) -> Unit,
    onGenerateFlashcards: (StudyNote, (String, List<Flashcard>) -> Unit) -> Unit
) {
    var query by remember { mutableStateOf("") }
    var editingNote by remember { mutableStateOf<StudyNote?>(null) }
    var showCreate by remember { mutableStateOf(false) }
    var flashcardDeck by remember { mutableStateOf<Pair<String, List<Flashcard>>?>(null) }

    val filtered = remember(notes, query) {
        val q = query.trim().lowercase()
        if (q.isBlank()) notes
        else notes.filter {
            it.title.lowercase().contains(q) ||
                it.subject.lowercase().contains(q) ||
                it.content.lowercase().contains(q)
        }
    }

    Scaffold(
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showCreate = true },
                modifier = Modifier.testTag("add_note_fab")
            ) {
                Icon(Icons.Rounded.Add, contentDescription = "Create note")
            }
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Text("Smart Notes & Flashcards", style = MaterialTheme.typography.headlineMedium)
                Text(
                    "Automatically cached offline for seamless study without internet.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            item {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text("Search notes by title or subject...") },
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                )
            }
            if (filtered.isEmpty()) {
                item {
                    EmptyStatePanel(
                        icon = Icons.Rounded.StickyNote2,
                        title = "No notes saved yet",
                        description = "Tap + to create a note or save explanations directly from Dino AI Tutor."
                    )
                }
            } else {
                items(filtered, key = { it.id }) { note ->
                    val cards = remember(note.flashcardsJson) { JsonCodec.decodeFlashcards(note.flashcardsJson) }
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surface,
                        tonalElevation = 2.dp,
                        modifier = Modifier.fillMaxWidth().clickable { editingNote = note }
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(note.title, style = MaterialTheme.typography.titleMedium)
                                    Text(
                                        "${note.subject}${if (note.chapter.isNotBlank()) " • ${note.chapter}" else ""}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                                IconButton(onClick = { onDeleteNote(note.id) }) {
                                    Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete note")
                                }
                            }
                            Text(
                                note.summary.ifBlank { note.content },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 3
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(
                                    onClick = {
                                        if (cards.isNotEmpty()) {
                                            flashcardDeck = note.title to cards
                                        } else {
                                            onGenerateFlashcards(note) { _, gen ->
                                                if (gen.isNotEmpty()) flashcardDeck = note.title to gen
                                            }
                                        }
                                    },
                                    enabled = !isAiBusy,
                                    modifier = Modifier.height(48.dp)
                                ) {
                                    if (isAiBusy) {
                                        CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
                                    } else {
                                        Icon(
                                            if (cards.isNotEmpty()) Icons.Rounded.Style else Icons.Rounded.AutoAwesome,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                    Spacer(Modifier.width(6.dp))
                                    Text(if (cards.isNotEmpty()) "Study ${cards.size} Cards" else "AI Flashcards")
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCreate || editingNote != null) {
        val current = editingNote
        var title by remember(current) { mutableStateOf(current?.title ?: "") }
        var subj by remember(current) { mutableStateOf(current?.subject ?: "Science") }
        var chap by remember(current) { mutableStateOf(current?.chapter ?: "") }
        var body by remember(current) { mutableStateOf(current?.content ?: "") }
        var formulas by remember(current) { mutableStateOf(current?.formulas ?: "") }

        AlertDialog(
            onDismissRequest = { showCreate = false; editingNote = null },
            title = { Text(if (current == null) "New Smart Note" else "Edit Note") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Title") }, singleLine = true)
                    OutlinedTextField(value = subj, onValueChange = { subj = it }, label = { Text("Subject") }, singleLine = true)
                    OutlinedTextField(value = chap, onValueChange = { chap = it }, label = { Text("Chapter") }, singleLine = true)
                    OutlinedTextField(value = body, onValueChange = { body = it }, label = { Text("Notes Content") }, minLines = 3)
                    OutlinedTextField(value = formulas, onValueChange = { formulas = it }, label = { Text("Key Formulas") }, singleLine = true)
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onSaveNote(
                            current?.id,
                            title,
                            subj,
                            chap,
                            body,
                            current?.summary.orEmpty(),
                            formulas,
                            current?.flashcardsJson ?: "[]"
                        )
                        showCreate = false
                        editingNote = null
                    },
                    enabled = title.isNotBlank() && body.isNotBlank()
                ) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { showCreate = false; editingNote = null }) { Text("Cancel") }
            }
        )
    }

    flashcardDeck?.let { (deckTitle, cards) ->
        var idx by remember(deckTitle) { mutableIntStateOf(0) }
        var flipped by remember(idx) { mutableStateOf(false) }
        val card = cards[idx]

        AlertDialog(
            onDismissRequest = { flashcardDeck = null },
            title = { Text("$deckTitle (${idx + 1}/${cards.size})") },
            text = {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = if (flipped) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(180.dp)
                        .clickable { flipped = !flipped }
                ) {
                    Column(
                        modifier = Modifier.fillMaxSize().padding(18.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Text(
                            if (flipped) "ANSWER" else "QUESTION",
                            style = MaterialTheme.typography.labelSmall
                        )
                        Spacer(Modifier.height(10.dp))
                        Text(
                            if (flipped) card.back else card.front,
                            style = MaterialTheme.typography.titleMedium,
                            textAlign = TextAlign.Center
                        )
                        Spacer(Modifier.height(8.dp))
                        Text("Tap card to flip", style = MaterialTheme.typography.bodySmall)
                    }
                }
            },
            confirmButton = {
                Button(onClick = { idx = (idx + 1) % cards.size; flipped = false }) { Text("Next Card") }
            },
            dismissButton = {
                TextButton(onClick = { flashcardDeck = null }) { Text("Close") }
            }
        )
    }
}
