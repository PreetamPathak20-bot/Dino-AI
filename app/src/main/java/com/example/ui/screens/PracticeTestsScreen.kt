package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Quiz
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.QuizAttempt
import com.example.data.QuizQuestion
import com.example.ui.components.EmptyStatePanel
import com.example.ui.theme.AmberStreak
import com.example.ui.theme.MintSuccess
import kotlinx.coroutines.delay

@Composable
fun PracticeTestsScreen(
    classLevel: String,
    questions: List<QuizQuestion>,
    quizMeta: Triple<String, String, String>,
    isGenerating: Boolean,
    errorMessage: String?,
    pastAttempts: List<QuizAttempt>,
    onGenerateTest: (subject: String, classLevel: String, topic: String, difficulty: String, count: Int) -> Unit,
    onSubmitAttempt: (topic: String, subject: String, classLevel: String, difficulty: String, score: Int, total: Int, weakTopics: List<String>, durationSec: Int) -> Unit,
    onClearQuiz: () -> Unit
) {
    var subject by remember { mutableStateOf("Science") }
    var topic by remember { mutableStateOf("") }
    var difficulty by remember { mutableStateOf("Standard") }
    var questionCount by remember { mutableIntStateOf(5) }
    var timedMode by remember { mutableStateOf(true) }

    var activeQuestions by remember(questions) { mutableStateOf(questions) }
    var currentIndex by remember(activeQuestions) { mutableIntStateOf(0) }
    val selectedAnswers = remember(activeQuestions) { mutableStateMapOf<Int, Int>() }
    val markedForReview = remember(activeQuestions) { mutableStateMapOf<Int, Boolean>() }
    var submitted by remember(activeQuestions) { mutableStateOf(false) }
    var elapsedSeconds by remember(activeQuestions) { mutableIntStateOf(0) }

    val timeLimitSec = activeQuestions.size * 60

    LaunchedEffect(activeQuestions, submitted, timedMode) {
        if (activeQuestions.isNotEmpty() && !submitted) {
            while (!submitted) {
                delay(1000L)
                elapsedSeconds++
                if (timedMode && elapsedSeconds >= timeLimitSec) {
                    submitted = true
                    val score = activeQuestions.indices.count { selectedAnswers[it] == activeQuestions[it].correctIndex }
                    val weak = activeQuestions.indices
                        .filter { selectedAnswers[it] != activeQuestions[it].correctIndex }
                        .map { activeQuestions[it].topicTag }.distinct()
                    onSubmitAttempt(quizMeta.first, quizMeta.second, classLevel, quizMeta.third, score, activeQuestions.size, weak, elapsedSeconds)
                }
            }
        }
    }

    if (activeQuestions.isEmpty()) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Text("CBSE Practice Tests", style = MaterialTheme.typography.headlineMedium)
                Text(
                    "Latest competency, assertion-reason & conceptual MCQs powered by Dino AI.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            item {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 2.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text("Configure Test", style = MaterialTheme.typography.titleMedium)
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            listOf("Mathematics", "Science", "Physics", "Chemistry", "Biology", "English", "Social Science").forEach { s ->
                                FilterChip(selected = subject == s, onClick = { subject = s }, label = { Text(s) })
                            }
                        }
                        OutlinedTextField(
                            value = topic,
                            onValueChange = { topic = it },
                            label = { Text("Chapter or Topic") },
                            placeholder = { Text("e.g., Quadratic Equations, Electricity") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().testTag("quiz_topic_input")
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf("Foundation", "Standard", "Exam Tough").forEach { d ->
                                FilterChip(selected = difficulty == d, onClick = { difficulty = d }, label = { Text(d) })
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text("Questions:", style = MaterialTheme.typography.labelLarge)
                            listOf(5, 8, 10).forEach { c ->
                                FilterChip(selected = questionCount == c, onClick = { questionCount = c }, label = { Text("$c") })
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Rounded.Timer, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Timed mode (1 min/question)", style = MaterialTheme.typography.bodyMedium)
                            }
                            Switch(checked = timedMode, onCheckedChange = { timedMode = it })
                        }
                        Button(
                            onClick = { onGenerateTest(subject, classLevel, topic.trim(), difficulty, questionCount) },
                            enabled = topic.isNotBlank() && !isGenerating,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth().height(50.dp).testTag("generate_quiz_button")
                        ) {
                            if (isGenerating) {
                                CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
                                Spacer(Modifier.width(10.dp))
                                Text("Generating CBSE Test...")
                            } else {
                                Text("Generate Practice Test")
                            }
                        }
                        if (!errorMessage.isNullOrBlank()) {
                            Text(errorMessage.orEmpty(), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }
            item {
                Text("Recent Attempts", style = MaterialTheme.typography.titleMedium)
            }
            if (pastAttempts.isEmpty()) {
                item {
                    EmptyStatePanel(
                        icon = Icons.Rounded.Quiz,
                        title = "No attempts yet",
                        description = "Generate your first AI practice test above to track real accuracy."
                    )
                }
            } else {
                items(pastAttempts.take(8), key = { it.id }) { attempt ->
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surface,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(attempt.topic, style = MaterialTheme.typography.titleSmall)
                                Text(
                                    "${attempt.subject} • ${attempt.difficulty}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Text(
                                "${attempt.score}/${attempt.totalQuestions} (${attempt.percentage}%)",
                                style = MaterialTheme.typography.labelLarge,
                                color = if (attempt.percentage >= 70) MintSuccess else AmberStreak
                            )
                        }
                    }
                }
            }
        }
    } else if (!submitted) {
        val q = activeQuestions[currentIndex]
        val isMarked = markedForReview[currentIndex] == true
        val progress = (currentIndex + 1).toFloat() / activeQuestions.size.toFloat()

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    "Question ${currentIndex + 1} / ${activeQuestions.size}",
                    style = MaterialTheme.typography.titleMedium
                )
                if (timedMode) {
                    val left = (timeLimitSec - elapsedSeconds).coerceAtLeast(0)
                    Text(
                        String.format("%02d:%02d", left / 60, left % 60),
                        style = MaterialTheme.typography.labelLarge,
                        color = if (left < 30) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
                    )
                }
            }
            LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(999.dp))
            )

            LazyColumn(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                item {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surface,
                        tonalElevation = 2.dp,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text(
                                "${q.questionStyle} • ${q.topicTag}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Spacer(Modifier.height(8.dp))
                            Text(q.question, style = MaterialTheme.typography.titleMedium)
                        }
                    }
                }
                q.options.forEachIndexed { optIdx, optText ->
                    item {
                        val isSelected = selectedAnswers[currentIndex] == optIdx
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = if (isSelected) MaterialTheme.colorScheme.primaryContainer
                            else MaterialTheme.colorScheme.surface,
                            border = BorderStroke(
                                1.5.dp,
                                if (isSelected) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.outlineVariant
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { selectedAnswers[currentIndex] = optIdx }
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    "${('A' + optIdx)}.",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Spacer(Modifier.width(10.dp))
                                Text(optText, style = MaterialTheme.typography.bodyLarge)
                            }
                        }
                    }
                }
                item {
                    OutlinedButton(
                        onClick = { markedForReview[currentIndex] = !isMarked },
                        modifier = Modifier.height(48.dp)
                    ) {
                        Icon(
                            if (isMarked) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(if (isMarked) "Marked for Review" else "Mark for Review")
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = { if (currentIndex > 0) currentIndex-- },
                    enabled = currentIndex > 0,
                    modifier = Modifier.weight(1f).height(48.dp)
                ) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Prev")
                }
                if (currentIndex < activeQuestions.lastIndex) {
                    Button(
                        onClick = { currentIndex++ },
                        modifier = Modifier.weight(1f).height(48.dp)
                    ) {
                        Text("Next")
                        Spacer(Modifier.width(4.dp))
                        Icon(Icons.AutoMirrored.Rounded.ArrowForward, contentDescription = null, modifier = Modifier.size(18.dp))
                    }
                } else {
                    Button(
                        onClick = {
                            submitted = true
                            val score = activeQuestions.indices.count { selectedAnswers[it] == activeQuestions[it].correctIndex }
                            val weak = activeQuestions.indices
                                .filter { selectedAnswers[it] != activeQuestions[it].correctIndex }
                                .map { activeQuestions[it].topicTag }.distinct()
                            onSubmitAttempt(quizMeta.first, quizMeta.second, classLevel, quizMeta.third, score, activeQuestions.size, weak, elapsedSeconds)
                        },
                        modifier = Modifier.weight(1f).height(48.dp).testTag("submit_quiz_button")
                    ) {
                        Text("Submit Test")
                    }
                }
            }
        }
    } else {
        val score = activeQuestions.indices.count { selectedAnswers[it] == activeQuestions[it].correctIndex }
        val pct = ((score.toFloat() / activeQuestions.size) * 100f).toInt()
        val wrongQuestions = activeQuestions.indices
            .filter { selectedAnswers[it] != activeQuestions[it].correctIndex }
            .map { activeQuestions[it] }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = MintSuccess, modifier = Modifier.size(40.dp))
                        Spacer(Modifier.height(8.dp))
                        Text("Score: $score / ${activeQuestions.size} ($pct%)", style = MaterialTheme.typography.headlineMedium)
                        Text("Completed in ${elapsedSeconds}s", style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    if (wrongQuestions.isNotEmpty()) {
                        Button(
                            onClick = { activeQuestions = wrongQuestions },
                            modifier = Modifier.weight(1f).height(48.dp)
                        ) {
                            Icon(Icons.Rounded.Replay, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Retry Missed")
                        }
                    }
                    OutlinedButton(
                        onClick = onClearQuiz,
                        modifier = Modifier.weight(1f).height(48.dp)
                    ) { Text("New Test") }
                }
            }
            items(activeQuestions.indices.toList()) { idx ->
                val q = activeQuestions[idx]
                val picked = selectedAnswers[idx]
                val isCorrect = picked == q.correctIndex
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            if (isCorrect) "Q${idx + 1} • Correct" else "Q${idx + 1} • Needs Review",
                            style = MaterialTheme.typography.labelLarge,
                            color = if (isCorrect) MintSuccess else MaterialTheme.colorScheme.error
                        )
                        Text(q.question, style = MaterialTheme.typography.titleSmall)
                        Text(
                            "Correct answer: ${q.options.getOrElse(q.correctIndex) { "" }}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MintSuccess
                        )
                        if (q.explanation.isNotBlank()) {
                            Text(
                                q.explanation,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}
