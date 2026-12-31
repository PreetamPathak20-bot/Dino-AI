package com.example.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Draw
import androidx.compose.material.icons.rounded.Insights
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Settings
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
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.ExplanationMode
import com.example.data.PlanPriority
import com.example.data.QuizAttempt
import com.example.data.StudyPlanTask
import com.example.data.UserProfile
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.MetricPillCard
import com.example.ui.theme.AmberStreak
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.ElectricViolet
import com.example.ui.theme.MintSuccess
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun HubScreen(
    onOpenPdf: () -> Unit,
    onOpenLibrary: () -> Unit,
    onOpenWhiteboard: () -> Unit,
    onOpenNotes: () -> Unit,
    onOpenPlanner: () -> Unit,
    onOpenAnalytics: () -> Unit,
    onOpenSettings: () -> Unit
) {
    val items = listOf(
        Triple("Study PDF Generator", "Create real multi-page CBSE notes cached offline", Icons.Rounded.PictureAsPdf to onOpenPdf),
        Triple("PDF & NCERT Library", "Upload documents for grounded AI Q&A", Icons.Rounded.MenuBook to onOpenLibrary),
        Triple("AI Whiteboard", "Draw concepts & tap AI Explain side-by-side", Icons.Rounded.Draw to onOpenWhiteboard),
        Triple("Smart Notes & Cards", "Offline notes, summaries & flip flashcards", Icons.Rounded.StickyNote2 to onOpenNotes),
        Triple("AI Study Planner", "Weekly revision plans adapted to weak topics", Icons.Rounded.CalendarMonth to onOpenPlanner),
        Triple("Progress & Streaks", "Real quiz scores, study minutes & milestones", Icons.Rounded.Insights to onOpenAnalytics),
        Triple("Memory & Settings", "Class, explanation style, dark mode & logout", Icons.Rounded.Settings to onOpenSettings)
    )
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Text("Learning Hub", style = MaterialTheme.typography.headlineMedium)
            Text(
                "Tools, offline library, analytics, and personalization.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        items(items) { (title, subtitle, pair) ->
            HubRow(title, subtitle, pair.first, pair.second)
        }
    }
}

@Composable
private fun HubRow(title: String, subtitle: String, icon: ImageVector, onClick: () -> Unit) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 2.dp,
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick)
    ) {
        Row(modifier = Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            }
            Spacer(Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
fun StudyPlannerScreen(
    tasks: List<StudyPlanTask>,
    isBusy: Boolean,
    onAddTask: (String, String, String, String, PlanPriority) -> Unit,
    onToggleTask: (StudyPlanTask) -> Unit,
    onDeleteTask: (String) -> Unit,
    onGenerateAiPlan: () -> Unit
) {
    var showAdd by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text("AI Study Planner", style = MaterialTheme.typography.headlineMedium)
            Text(
                "Healthy, balanced schedules tailored to your goals and quiz history.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                Button(
                    onClick = onGenerateAiPlan,
                    enabled = !isBusy,
                    modifier = Modifier.weight(1f).height(48.dp).testTag("ai_study_plan_button")
                ) {
                    if (isBusy) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
                    else {
                        Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Generate AI Plan")
                    }
                }
                OutlinedButton(
                    onClick = { showAdd = true },
                    modifier = Modifier.height(48.dp)
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Add")
                }
            }
        }
        if (tasks.isEmpty()) {
            item {
                EmptyStatePanel(
                    icon = Icons.Rounded.CalendarMonth,
                    title = "No tasks scheduled",
                    description = "Let Dino AI build your weekly revision plan or add a chapter manually."
                )
            }
        } else {
            items(tasks, key = { it.id }) { task ->
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = { onToggleTask(task) }) {
                            Icon(
                                if (task.completed) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                                contentDescription = if (task.completed) "Mark incomplete" else "Mark complete",
                                tint = if (task.completed) MintSuccess else MaterialTheme.colorScheme.outline
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(task.chapter, style = MaterialTheme.typography.titleSmall)
                            Text(
                                "${task.subject} • Due ${task.targetDate} • ${task.priority}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (task.goal.isNotBlank()) {
                                Text(task.goal, style = MaterialTheme.typography.bodySmall)
                            }
                        }
                        IconButton(onClick = { onDeleteTask(task.id) }) {
                            Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete task")
                        }
                    }
                }
            }
        }
    }

    if (showAdd) {
        val today = remember { SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date()) }
        var subj by remember { mutableStateOf("Mathematics") }
        var chap by remember { mutableStateOf("") }
        var date by remember { mutableStateOf(today) }
        var goal by remember { mutableStateOf("") }
        var prio by remember { mutableStateOf(PlanPriority.MEDIUM) }

        AlertDialog(
            onDismissRequest = { showAdd = false },
            title = { Text("Add Study Task") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = subj, onValueChange = { subj = it }, label = { Text("Subject") }, singleLine = true)
                    OutlinedTextField(value = chap, onValueChange = { chap = it }, label = { Text("Chapter") }, singleLine = true)
                    OutlinedTextField(value = date, onValueChange = { date = it }, label = { Text("Target Date (YYYY-MM-DD)") }, singleLine = true)
                    OutlinedTextField(value = goal, onValueChange = { goal = it }, label = { Text("Goal") }, singleLine = true)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        PlanPriority.entries.forEach { p ->
                            FilterChip(selected = prio == p, onClick = { prio = p }, label = { Text(p.label) })
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onAddTask(subj, chap, date, goal, prio)
                        showAdd = false
                    },
                    enabled = chap.isNotBlank()
                ) { Text("Add") }
            },
            dismissButton = { TextButton(onClick = { showAdd = false }) { Text("Cancel") } }
        )
    }
}

@Composable
fun AnalyticsScreen(
    profile: UserProfile?,
    attempts: List<QuizAttempt>,
    completedTasks: Int
) {
    val streak = profile?.currentStreak ?: 0L
    val longest = profile?.longestStreak ?: 0L
    val sessions = profile?.totalSessions ?: 0L
    val minutes = profile?.totalStudyMinutes ?: 0L
    val milestones = listOf(3, 7, 15, 30, 50, 100)
    val barColor = MaterialTheme.colorScheme.primary
    val trackColor = MaterialTheme.colorScheme.surfaceVariant

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Text("Progress & Streaks", style = MaterialTheme.typography.headlineMedium)
            Text(
                "All metrics come strictly from your recorded learning sessions and test attempts.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                MetricPillCard("Current Streak", "$streak d", Icons.Rounded.LocalFireDepartment, AmberStreak, Modifier.weight(1f))
                MetricPillCard("Longest Streak", "$longest d", Icons.Rounded.LocalFireDepartment, ElectricViolet, Modifier.weight(1f))
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                MetricPillCard("Study Minutes", "$minutes m", Icons.Rounded.Insights, ElectricBlue, Modifier.weight(1f))
                MetricPillCard("Tasks Done", "$completedTasks", Icons.Rounded.CheckCircle, MintSuccess, Modifier.weight(1f))
            }
        }
        item {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Streak Milestones", style = MaterialTheme.typography.titleMedium)
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        milestones.forEach { m ->
                            val reached = longest >= m
                            Surface(
                                shape = CircleShape,
                                color = if (reached) AmberStreak.copy(alpha = 0.2f) else MaterialTheme.colorScheme.surfaceVariant
                            ) {
                                Text(
                                    "${m}d",
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (reached) AmberStreak else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                    Text(
                        "Healthy pacing matters more than perfection. Rest days keep your brain sharp!",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
        item {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Recent Quiz Scores ($sessions total sessions)", style = MaterialTheme.typography.titleMedium)
                    if (attempts.isEmpty()) {
                        Text(
                            "No recorded quiz scores yet. Take a practice test to populate this chart.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        val recent = attempts.take(7).reversed()
                        Canvas(modifier = Modifier.fillMaxWidth().height(120.dp)) {
                            val gap = 12f
                            val bw = ((size.width - gap * (recent.size - 1)) / recent.size).coerceAtLeast(16f)
                            recent.forEachIndexed { idx, a ->
                                val x = idx * (bw + gap)
                                drawRoundRect(
                                    color = trackColor,
                                    topLeft = Offset(x, 0f),
                                    size = Size(bw, size.height),
                                    cornerRadius = CornerRadius(10f, 10f)
                                )
                                val h = (size.height * (a.percentage.coerceIn(0L, 100L) / 100f)).coerceAtLeast(8f)
                                drawRoundRect(
                                    color = barColor,
                                    topLeft = Offset(x, size.height - h),
                                    size = Size(bw, h),
                                    cornerRadius = CornerRadius(10f, 10f)
                                )
                            }
                        }
                        recent.forEach { a ->
                            Text(
                                "${a.topic}: ${a.percentage}% (${a.score}/${a.totalQuestions})",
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

@Composable
fun SettingsAndMemoryScreen(
    profile: UserProfile?,
    darkTheme: Boolean,
    onToggleTheme: (Boolean) -> Unit,
    onSavePreferences: (name: String, classLevel: String, mode: ExplanationMode, subjects: List<String>, goals: String, goalMin: Long, dark: Boolean, reminders: Boolean) -> Unit,
    onClearMemory: () -> Unit,
    onSignOut: () -> Unit
) {
    var name by remember(profile?.displayName) { mutableStateOf(profile?.displayName ?: "Student") }
    var classLevel by remember(profile?.classLevel) { mutableStateOf(profile?.classLevel ?: "Class 10 CBSE") }
    var mode by remember(profile?.explanationMode) { mutableStateOf(ExplanationMode.safeValueOf(profile?.explanationMode)) }
    var subjectsText by remember(profile?.subjects) { mutableStateOf(profile?.subjects?.joinToString(", ") ?: "Mathematics, Science") }
    var goals by remember(profile?.learningGoals) { mutableStateOf(profile?.learningGoals.orEmpty()) }
    var goalMin by remember(profile?.dailyGoalMinutes) { mutableStateOf((profile?.dailyGoalMinutes ?: 30L).toString()) }
    var reminders by remember(profile?.remindersEnabled) { mutableStateOf(profile?.remindersEnabled ?: false) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text("Learning Memory & Settings", style = MaterialTheme.typography.headlineMedium)
            Text(
                "Control what Dino AI remembers to personalize your tutoring.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        item {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Display Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = classLevel, onValueChange = { classLevel = it }, label = { Text("Class / Grade") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = subjectsText, onValueChange = { subjectsText = it }, label = { Text("Subjects (comma-separated)") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = goals, onValueChange = { goals = it }, label = { Text("Learning Goals") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = goalMin, onValueChange = { goalMin = it.filter(Char::isDigit) }, label = { Text("Daily Goal (minutes)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Text("Preferred Explanation Mode", style = MaterialTheme.typography.labelLarge)
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        ExplanationMode.entries.forEach { m ->
                            FilterChip(selected = mode == m, onClick = { mode = m }, label = { Text(m.label) })
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Dark Navy Theme", style = MaterialTheme.typography.bodyLarge)
                        Switch(checked = darkTheme, onCheckedChange = onToggleTheme)
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Gentle Study Reminders", style = MaterialTheme.typography.bodyLarge)
                        Switch(checked = reminders, onCheckedChange = { reminders = it })
                    }
                    Button(
                        onClick = {
                            onSavePreferences(
                                name,
                                classLevel,
                                mode,
                                subjectsText.split(",").map { it.trim() }.filter { it.isNotBlank() },
                                goals,
                                goalMin.toLongOrNull() ?: 30L,
                                darkTheme,
                                reminders
                            )
                        },
                        modifier = Modifier.fillMaxWidth().height(50.dp).testTag("save_preferences_button")
                    ) { Text("Save Preferences") }
                }
            }
        }
        item {
            OutlinedButton(
                onClick = onClearMemory,
                modifier = Modifier.fillMaxWidth().height(48.dp)
            ) { Text("Reset AI Learning Memory") }
        }
        item {
            OutlinedButton(
                onClick = onSignOut,
                modifier = Modifier.fillMaxWidth().height(48.dp).testTag("sign_out_button")
            ) {
                Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Sign Out")
            }
        }
    }
}
