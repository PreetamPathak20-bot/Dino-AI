package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Draw
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Insights
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Quiz
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.StickyNote2
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.TrendingUp
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.QuizAttempt
import com.example.data.StudyNote
import com.example.data.StudyPlanTask
import com.example.data.StudyRoom
import com.example.data.UserProfile
import com.example.ui.components.ConnectivityBadge
import com.example.ui.components.DinoGradientCard
import com.example.ui.components.MetricPillCard
import com.example.ui.components.SectionHeader
import com.example.ui.theme.AmberStreak
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.ElectricViolet
import com.example.ui.theme.MintSuccess

@Composable
fun DashboardScreen(
    profile: UserProfile?,
    notes: List<StudyNote>,
    quizAttempts: List<QuizAttempt>,
    studyPlans: List<StudyPlanTask>,
    studyRooms: List<StudyRoom>,
    isOnline: Boolean,
    onOpenTutor: () -> Unit,
    onOpenTests: () -> Unit,
    onOpenRooms: () -> Unit,
    onOpenStudyPdf: () -> Unit,
    onOpenNotes: () -> Unit,
    onOpenWhiteboard: () -> Unit,
    onOpenPlanner: () -> Unit,
    onOpenAnalytics: () -> Unit,
    onOpenLibrary: () -> Unit
) {
    val name = profile?.displayName?.ifBlank { "Student" } ?: "Student"
    val classLevel = profile?.classLevel ?: "Class 10 CBSE"
    val streak = profile?.currentStreak ?: 0L
    val sessions = profile?.totalSessions ?: 0L
    val totalMinutes = profile?.totalStudyMinutes ?: 0L
    val dailyGoal = (profile?.dailyGoalMinutes ?: 30L).coerceAtLeast(1L)
    val avgQuiz = if (quizAttempts.isEmpty()) 0 else quizAttempts.map { it.percentage }.average().toInt()
    val weakTopics = quizAttempts.flatMap { it.weakTopics }.distinct().take(4)
    val pendingTasks = studyPlans.filter { !it.completed }.take(3)
    val goalProgress = (totalMinutes.toFloat() / dailyGoal.toFloat()).coerceIn(0f, 1f)

    val previewHero = if (LocalInspectionMode.current) {
        painterResource(R.drawable.img_dino_hero_1798730256316)
    } else null

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Header greeting
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Welcome back, $name",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = "$classLevel  •  Dino AI Companion",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                ConnectivityBadge(isOnline = isOnline)
            }
        }

        // Hero Dino Welcome Banner
        item {
            DinoGradientCard(
                modifier = Modifier
                    .clickable(onClick = onOpenTutor)
                    .testTag("dashboard_hero_tutor_card"),
                colors = listOf(
                    Color(0xFF172554),
                    Color(0xFF312E81)
                )
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (streak > 0) "$streak-day streak! Rest-friendly pace." else "Ready to learn something new?",
                            style = MaterialTheme.typography.labelMedium,
                            color = ElectricBlue
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "Ask Dino AI Tutor",
                            style = MaterialTheme.typography.titleLarge,
                            color = Color.White
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "Voice or text explanations, Socratic hints & CBSE board tips.",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFFCBD5E1)
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    AsyncImage(
                        model = R.drawable.img_dino_hero_1798730256316,
                        contentDescription = "Dino AI mascot",
                        placeholder = previewHero,
                        error = previewHero,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(84.dp)
                            .clip(RoundedCornerShape(18.dp))
                    )
                }
            }
        }

        // Real Metrics Grid (Zero Fabricated Numbers)
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                MetricPillCard(
                    label = "Streak",
                    value = "$streak d",
                    icon = Icons.Rounded.LocalFireDepartment,
                    accent = AmberStreak,
                    modifier = Modifier.weight(1f)
                )
                MetricPillCard(
                    label = "Sessions",
                    value = "$sessions",
                    icon = Icons.Rounded.Timer,
                    accent = ElectricBlue,
                    modifier = Modifier.weight(1f)
                )
                MetricPillCard(
                    label = "Quiz Avg",
                    value = if (quizAttempts.isEmpty()) "—" else "$avgQuiz%",
                    icon = Icons.Rounded.TrendingUp,
                    accent = MintSuccess,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // Daily Goal Progress Card
        item {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 2.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onOpenAnalytics)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                Icons.Rounded.Insights,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                "Study Goal Progress",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        Text(
                            "$totalMinutes / $dailyGoal min",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    LinearProgressIndicator(
                        progress = { goalProgress },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(RoundedCornerShape(999.dp)),
                        color = MaterialTheme.colorScheme.primary,
                        trackColor = MaterialTheme.colorScheme.surfaceVariant
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = if (totalMinutes == 0L) "Complete a tutor session, quiz, or task to log your first real minutes."
                        else "Every small session counts. Take breaks whenever you need!",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // Quick Access Tools
        item {
            SectionHeader("Quick Study Tools", subtitle = "All offline-friendly notes & PDFs cached on device")
        }
        item {
            val actions = listOf(
                Triple("Study PDF", Icons.Rounded.PictureAsPdf, onOpenStudyPdf),
                Triple("Practice Test", Icons.Rounded.Quiz, onOpenTests),
                Triple("Smart Notes", Icons.Rounded.StickyNote2, onOpenNotes),
                Triple("Whiteboard", Icons.Rounded.Draw, onOpenWhiteboard),
                Triple("Study Rooms", Icons.Rounded.Groups, onOpenRooms),
                Triple("PDF Library", Icons.Rounded.MenuBook, onOpenLibrary),
            )
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                actions.chunked(2).forEach { pair ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        pair.forEach { (label, icon, onClick) ->
                            QuickToolTile(
                                label = label,
                                icon = icon,
                                onClick = onClick,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("quick_tool_${label.lowercase().replace(" ", "_")}")
                            )
                        }
                    }
                }
            }
        }

        // Collaborative Study Rooms Spotlight
        item {
            val previewRooms = if (LocalInspectionMode.current) {
                painterResource(R.drawable.img_study_rooms_1798730253990)
            } else null
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 2.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onOpenRooms)
                    .testTag("dashboard_rooms_card")
            ) {
                Column {
                    AsyncImage(
                        model = R.drawable.img_study_rooms_1798730253990,
                        contentDescription = "Collaborative study rooms illustration",
                        placeholder = previewRooms,
                        error = previewRooms,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(21f / 9f)
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                "Collaborative Study Rooms",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                if (studyRooms.isEmpty()) "Create a private room or join peers via invite code."
                                else "${studyRooms.size} active room(s) • Share notes, boards & group tests",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Icon(
                            Icons.Rounded.Groups,
                            contentDescription = null,
                            tint = ElectricViolet
                        )
                    }
                }
            }
        }

        // Weak Topics & Recommendations
        item {
            SectionHeader(
                title = "Recommended Revision",
                subtitle = if (weakTopics.isEmpty()) "Based on your upcoming quiz activity"
                else "Focus areas detected from your tests"
            )
            Spacer(Modifier.height(8.dp))
            if (weakTopics.isEmpty()) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(onClick = onOpenTests)
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Rounded.School, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(12.dp))
                        Text(
                            "Take your first CBSE practice test to unlock real weak-topic insights.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    weakTopics.forEach { topic ->
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surface,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(onClick = onOpenTutor)
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(10.dp)
                                        .clip(CircleShape)
                                        .background(AmberStreak)
                                )
                                Spacer(Modifier.width(10.dp))
                                Text(
                                    topic,
                                    style = MaterialTheme.typography.titleSmall,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    "Revise",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                }
            }
        }

        // Upcoming Study Plan Tasks
        if (pendingTasks.isNotEmpty()) {
            item {
                SectionHeader(
                    title = "Today's Study Plan",
                    trailing = {
                        Text(
                            "View All",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier
                                .clickable(onClick = onOpenPlanner)
                                .padding(8.dp)
                        )
                    }
                )
                Spacer(Modifier.height(6.dp))
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    pendingTasks.forEach { task ->
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surface,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(onClick = onOpenPlanner)
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    Icons.Rounded.CalendarMonth,
                                    contentDescription = null,
                                    tint = ElectricViolet,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(task.chapter, style = MaterialTheme.typography.titleSmall)
                                    Text(
                                        "${task.subject} • Due ${task.targetDate}",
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

        // Recently Saved Notes count
        if (notes.isNotEmpty()) {
            item {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(onClick = onOpenNotes)
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = ElectricBlue)
                        Spacer(Modifier.width(10.dp))
                        Text(
                            "Continue reading: ${notes.first().title} (${notes.size} notes cached offline)",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun QuickToolTile(
    label: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .height(64.dp)
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(
                        Brush.linearGradient(
                            listOf(
                                MaterialTheme.colorScheme.primary.copy(alpha = 0.2f),
                                MaterialTheme.colorScheme.secondary.copy(alpha = 0.2f)
                            )
                        )
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
            }
            Spacer(Modifier.width(10.dp))
            Text(
                label,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}
