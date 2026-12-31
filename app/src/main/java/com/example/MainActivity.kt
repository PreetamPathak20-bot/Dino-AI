package com.example

import android.content.Context
import android.content.Intent
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Quiz
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.ai.DinoAiService
import com.example.ai.configureAppCheck
import com.example.auth.signOutFromGoogle
import com.example.data.DinoRepository
import com.example.data.StudyRoomRepository
import com.example.data.provideDinoFirestore
import com.example.ui.DinoViewModel
import com.example.ui.StudyRoomsViewModel
import com.example.ui.screens.AnalyticsScreen
import com.example.ui.screens.AuthLandingScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.HubScreen
import com.example.ui.screens.NotesAndFlashcardsScreen
import com.example.ui.screens.PracticeTestsScreen
import com.example.ui.screens.SettingsAndMemoryScreen
import com.example.ui.screens.StudyPdfScreen
import com.example.ui.screens.StudyPlannerScreen
import com.example.ui.screens.StudyRoomsScreen
import com.example.ui.screens.TutorScreen
import com.example.ui.screens.WhiteboardScreen
import com.example.ui.theme.DinoAiTheme
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth

private enum class DinoRoute(val label: String, val icon: ImageVector) {
    HOME("Home", Icons.Rounded.Home),
    TUTOR("Tutor", Icons.Rounded.AutoAwesome),
    TESTS("Tests", Icons.Rounded.Quiz),
    ROOMS("Rooms", Icons.Rounded.Groups),
    HUB("Hub", Icons.Rounded.Dashboard),
    STUDY_PDF("Study PDF", Icons.Rounded.Dashboard),
    LIBRARY("Library", Icons.Rounded.Dashboard),
    WHITEBOARD("Whiteboard", Icons.Rounded.Dashboard),
    NOTES("Notes", Icons.Rounded.Dashboard),
    PLANNER("Planner", Icons.Rounded.Dashboard),
    ANALYTICS("Analytics", Icons.Rounded.Dashboard),
    SETTINGS("Settings", Icons.Rounded.Dashboard)
}

class MainActivity : ComponentActivity() {
    private var pendingInviteCode by mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Required App Check initialization with launch intent BEFORE Compose UI or Firebase calls.
        configureAppCheck(this, intent)
        enableEdgeToEdge()
        pendingInviteCode = extractRoomInviteCode(intent)

        setContent {
            DinoAiRoot(
                pendingInviteCode = pendingInviteCode,
                onConsumeInviteCode = { pendingInviteCode = null }
            )
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        extractRoomInviteCode(intent)?.let { pendingInviteCode = it }
    }

    private fun extractRoomInviteCode(intent: Intent?): String? {
        val data = intent?.data ?: return null
        if (data.scheme == "dinoai" && data.host == "room") {
            return data.lastPathSegment?.uppercase()?.takeIf { it.isNotBlank() }
        }
        return null
    }
}

@Composable
private fun DinoAiRoot(
    pendingInviteCode: String?,
    onConsumeInviteCode: () -> Unit
) {
    var darkTheme by remember { mutableStateOf(true) }
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    DinoAiTheme(darkTheme = darkTheme) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = MaterialTheme.colorScheme.background
        ) {
            val user = currentUser
            if (user == null) {
                AuthLandingScreen(onAuthSuccess = { currentUser = Firebase.auth.currentUser })
            } else {
                key(user.uid) {
                    DinoAuthenticatedShell(
                        uid = user.uid,
                        fallbackDisplayName = user.displayName ?: "Student",
                        darkTheme = darkTheme,
                        onSetDarkTheme = { darkTheme = it },
                        pendingInviteCode = pendingInviteCode,
                        onConsumeInviteCode = onConsumeInviteCode
                    )
                }
            }
        }
    }
}

@Composable
private fun DinoAuthenticatedShell(
    uid: String,
    fallbackDisplayName: String,
    darkTheme: Boolean,
    onSetDarkTheme: (Boolean) -> Unit,
    pendingInviteCode: String?,
    onConsumeInviteCode: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val db = remember(context) { provideDinoFirestore(context) }
    val aiService = remember { DinoAiService() }

    val dinoVm: DinoViewModel = viewModel(
        key = "dino_$uid",
        factory = viewModelFactory {
            initializer { DinoViewModel(DinoRepository(db), aiService) }
        }
    )
    val roomsVm: StudyRoomsViewModel = viewModel(
        key = "rooms_$uid",
        factory = viewModelFactory {
            initializer { StudyRoomsViewModel(StudyRoomRepository(db), aiService) }
        }
    )

    val profile by dinoVm.profile.collectAsStateWithLifecycle()
    val notes by dinoVm.notes.collectAsStateWithLifecycle()
    val chats by dinoVm.chats.collectAsStateWithLifecycle()
    val attempts by dinoVm.quizAttempts.collectAsStateWithLifecycle()
    val studyPlans by dinoVm.studyPlans.collectAsStateWithLifecycle()
    val whiteboards by dinoVm.whiteboards.collectAsStateWithLifecycle()
    val documents by dinoVm.documents.collectAsStateWithLifecycle()
    val bannerMessage by dinoVm.bannerMessage.collectAsStateWithLifecycle()

    val tutorMessages by dinoVm.chatMessages.collectAsStateWithLifecycle()
    val streamingReply by dinoVm.streamingReply.collectAsStateWithLifecycle()
    val isTutorLoading by dinoVm.isTutorLoading.collectAsStateWithLifecycle()
    val tutorError by dinoVm.tutorError.collectAsStateWithLifecycle()
    val selectedSubject by dinoVm.selectedSubject.collectAsStateWithLifecycle()
    val selectedMode by dinoVm.selectedMode.collectAsStateWithLifecycle()

    val quizQuestions by dinoVm.quizQuestions.collectAsStateWithLifecycle()
    val quizMeta by dinoVm.quizMeta.collectAsStateWithLifecycle()
    val isQuizGenerating by dinoVm.isQuizGenerating.collectAsStateWithLifecycle()
    val quizError by dinoVm.quizError.collectAsStateWithLifecycle()

    val pdfContent by dinoVm.generatedPdfContent.collectAsStateWithLifecycle()
    val pdfFile by dinoVm.generatedPdfFile.collectAsStateWithLifecycle()
    val isPdfGenerating by dinoVm.isPdfGenerating.collectAsStateWithLifecycle()
    val pdfError by dinoVm.pdfError.collectAsStateWithLifecycle()
    val offlinePdfs by dinoVm.offlinePdfFiles.collectAsStateWithLifecycle()
    val docAnswer by dinoVm.docAnswer.collectAsStateWithLifecycle()
    val isDocBusy by dinoVm.isDocBusy.collectAsStateWithLifecycle()
    val docError by dinoVm.docError.collectAsStateWithLifecycle()

    val wbExplanation by dinoVm.whiteboardExplanation.collectAsStateWithLifecycle()
    val isWbBusy by dinoVm.isWhiteboardBusy.collectAsStateWithLifecycle()
    val isPlannerBusy by dinoVm.isPlannerBusy.collectAsStateWithLifecycle()
    val isNoteAiBusy by dinoVm.isNoteAiBusy.collectAsStateWithLifecycle()

    val myRooms by roomsVm.myRooms.collectAsStateWithLifecycle()
    val selectedRoomId by roomsVm.selectedRoomId.collectAsStateWithLifecycle()
    val sharedItems by roomsVm.sharedItems.collectAsStateWithLifecycle()
    val groupQuizzes by roomsVm.groupQuizzes.collectAsStateWithLifecycle()
    val activeQuizId by roomsVm.activeQuizId.collectAsStateWithLifecycle()
    val submissions by roomsVm.activeQuizSubmissions.collectAsStateWithLifecycle()
    val isRoomsBusy by roomsVm.isBusy.collectAsStateWithLifecycle()
    val roomsStatus by roomsVm.statusMessage.collectAsStateWithLifecycle()

    val isOnline = rememberIsOnline(context)
    var route by remember { mutableStateOf(DinoRoute.HOME) }
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(profile?.darkTheme) {
        profile?.darkTheme?.let(onSetDarkTheme)
    }
    LaunchedEffect(bannerMessage) {
        if (!bannerMessage.isNullOrBlank()) {
            snackbarHostState.showSnackbar(bannerMessage.orEmpty())
            dinoVm.clearBanner()
        }
    }
    LaunchedEffect(pendingInviteCode) {
        if (!pendingInviteCode.isNullOrBlank()) {
            route = DinoRoute.ROOMS
        }
    }

    val topLevelTabs = listOf(DinoRoute.HOME, DinoRoute.TUTOR, DinoRoute.TESTS, DinoRoute.ROOMS, DinoRoute.HUB)
    val selectedTopTab = when (route) {
        DinoRoute.STUDY_PDF, DinoRoute.LIBRARY, DinoRoute.WHITEBOARD,
        DinoRoute.NOTES, DinoRoute.PLANNER, DinoRoute.ANALYTICS, DinoRoute.SETTINGS -> DinoRoute.HUB
        else -> route
    }

    val displayName = profile?.displayName?.ifBlank { fallbackDisplayName } ?: fallbackDisplayName
    val classLevel = profile?.classLevel ?: "Class 10 CBSE"

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            snackbarHost = { SnackbarHost(snackbarHostState) },
            contentWindowInsets = WindowInsets.safeDrawing,
            bottomBar = {
                if (!useRail) {
                    NavigationBar {
                        topLevelTabs.forEach { tab ->
                            NavigationBarItem(
                                selected = selectedTopTab == tab,
                                onClick = { route = tab },
                                icon = { Icon(tab.icon, contentDescription = tab.label) },
                                label = { Text(tab.label, style = MaterialTheme.typography.labelMedium) }
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useRail) {
                    NavigationRail {
                        topLevelTabs.forEach { tab ->
                            NavigationRailItem(
                                selected = selectedTopTab == tab,
                                onClick = { route = tab },
                                icon = { Icon(tab.icon, contentDescription = tab.label) },
                                label = { Text(tab.label) }
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                    when (route) {
                        DinoRoute.HOME -> DashboardScreen(
                            profile = profile,
                            notes = notes,
                            quizAttempts = attempts,
                            studyPlans = studyPlans,
                            studyRooms = myRooms,
                            isOnline = isOnline,
                            onOpenTutor = { route = DinoRoute.TUTOR },
                            onOpenTests = { route = DinoRoute.TESTS },
                            onOpenRooms = { route = DinoRoute.ROOMS },
                            onOpenStudyPdf = { route = DinoRoute.STUDY_PDF },
                            onOpenNotes = { route = DinoRoute.NOTES },
                            onOpenWhiteboard = { route = DinoRoute.WHITEBOARD },
                            onOpenPlanner = { route = DinoRoute.PLANNER },
                            onOpenAnalytics = { route = DinoRoute.ANALYTICS },
                            onOpenLibrary = { route = DinoRoute.LIBRARY }
                        )
                        DinoRoute.TUTOR -> TutorScreen(
                            messages = tutorMessages,
                            streamingReply = streamingReply,
                            isLoading = isTutorLoading,
                            errorMessage = tutorError,
                            selectedSubject = selectedSubject,
                            selectedMode = selectedMode,
                            savedChats = chats,
                            onSelectSubject = dinoVm::setSubject,
                            onSelectMode = dinoVm::setExplanationMode,
                            onSendMessage = dinoVm::sendTutorMessage,
                            onRegenerate = dinoVm::regenerateLastReply,
                            onNewChat = dinoVm::startNewChat,
                            onLoadChat = dinoVm::loadChat,
                            onDeleteChat = dinoVm::deleteChat,
                            onSaveAsNote = dinoVm::saveExplanationAsNote
                        )
                        DinoRoute.TESTS -> PracticeTestsScreen(
                            classLevel = classLevel,
                            questions = quizQuestions,
                            quizMeta = quizMeta,
                            isGenerating = isQuizGenerating,
                            errorMessage = quizError,
                            pastAttempts = attempts,
                            onGenerateTest = { s, c, t, d, n -> dinoVm.generatePracticeTest(s, c, t, d, n) },
                            onSubmitAttempt = dinoVm::recordQuizAttempt,
                            onClearQuiz = dinoVm::clearActiveQuiz
                        )
                        DinoRoute.ROOMS -> StudyRoomsScreen(
                            currentUid = uid,
                            displayName = displayName,
                            classLevel = classLevel,
                            rooms = myRooms,
                            selectedRoomId = selectedRoomId,
                            sharedItems = sharedItems,
                            groupQuizzes = groupQuizzes,
                            activeQuizId = activeQuizId,
                            submissions = submissions,
                            savedNotes = notes,
                            savedWhiteboards = whiteboards,
                            isBusy = isRoomsBusy,
                            statusMessage = roomsStatus,
                            pendingJoinCode = pendingInviteCode,
                            onClearPendingJoinCode = onConsumeInviteCode,
                            onSelectRoom = roomsVm::selectRoom,
                            onCreateRoom = { n, s, c, d -> roomsVm.createRoom(n, s, c, d, displayName) },
                            onJoinRoom = roomsVm::joinRoomByCode,
                            onLeaveOrDelete = { r -> roomsVm.leaveOrDeleteRoom(r, uid) },
                            onShareMessage = { r, m -> roomsVm.shareMessage(r, displayName, m) },
                            onShareNote = { r, n -> roomsVm.shareNote(r, displayName, n) },
                            onShareWhiteboard = { r, b -> roomsVm.shareWhiteboard(r, displayName, b) },
                            onCreateGroupQuiz = { r, t, c -> roomsVm.createAiGroupQuiz(r, displayName, t, c) },
                            onSelectGroupQuiz = roomsVm::selectGroupQuiz,
                            onSubmitGroupQuizScore = { r, qid, s, tot -> roomsVm.submitGroupQuizScore(r, qid, displayName, s, tot) }
                        )
                        DinoRoute.HUB -> HubScreen(
                            onOpenPdf = { route = DinoRoute.STUDY_PDF },
                            onOpenLibrary = { route = DinoRoute.LIBRARY },
                            onOpenWhiteboard = { route = DinoRoute.WHITEBOARD },
                            onOpenNotes = { route = DinoRoute.NOTES },
                            onOpenPlanner = { route = DinoRoute.PLANNER },
                            onOpenAnalytics = { route = DinoRoute.ANALYTICS },
                            onOpenSettings = { route = DinoRoute.SETTINGS }
                        )
                        DinoRoute.STUDY_PDF -> {
                            BackHandler { route = DinoRoute.HUB }
                            StudyPdfScreen(
                                initialTab = 0,
                                classLevel = classLevel,
                                generatedContent = pdfContent,
                                generatedFile = pdfFile,
                                isGenerating = isPdfGenerating,
                                pdfError = pdfError,
                                offlineFiles = offlinePdfs,
                                documents = documents,
                                docAnswer = docAnswer,
                                isDocBusy = isDocBusy,
                                docError = docError,
                                onRefreshOffline = { dinoVm.refreshOfflinePdfs(context) },
                                onGeneratePdf = { s, c, ch, d, st -> dinoVm.generateStudyPdf(context, s, c, ch, d, st) },
                                onImportDocument = { u, n, s -> dinoVm.importDocument(context, u, n, s) },
                                onAskDocument = dinoVm::askAboutDocument,
                                onDeleteDocument = dinoVm::deleteDocument
                            )
                        }
                        DinoRoute.LIBRARY -> {
                            BackHandler { route = DinoRoute.HUB }
                            StudyPdfScreen(
                                initialTab = 1,
                                classLevel = classLevel,
                                generatedContent = pdfContent,
                                generatedFile = pdfFile,
                                isGenerating = isPdfGenerating,
                                pdfError = pdfError,
                                offlineFiles = offlinePdfs,
                                documents = documents,
                                docAnswer = docAnswer,
                                isDocBusy = isDocBusy,
                                docError = docError,
                                onRefreshOffline = { dinoVm.refreshOfflinePdfs(context) },
                                onGeneratePdf = { s, c, ch, d, st -> dinoVm.generateStudyPdf(context, s, c, ch, d, st) },
                                onImportDocument = { u, n, s -> dinoVm.importDocument(context, u, n, s) },
                                onAskDocument = dinoVm::askAboutDocument,
                                onDeleteDocument = dinoVm::deleteDocument
                            )
                        }
                        DinoRoute.WHITEBOARD -> {
                            BackHandler { route = DinoRoute.HUB }
                            WhiteboardScreen(
                                explanation = wbExplanation,
                                isBusy = isWbBusy,
                                onAiExplain = dinoVm::explainWhiteboard,
                                onSaveBoard = dinoVm::saveWhiteboard
                            )
                        }
                        DinoRoute.NOTES -> {
                            BackHandler { route = DinoRoute.HUB }
                            NotesAndFlashcardsScreen(
                                notes = notes,
                                isAiBusy = isNoteAiBusy,
                                onSaveNote = dinoVm::saveNote,
                                onDeleteNote = dinoVm::deleteNote,
                                onGenerateFlashcards = dinoVm::generateFlashcardsForNote
                            )
                        }
                        DinoRoute.PLANNER -> {
                            BackHandler { route = DinoRoute.HUB }
                            StudyPlannerScreen(
                                tasks = studyPlans,
                                isBusy = isPlannerBusy,
                                onAddTask = dinoVm::addPlanTask,
                                onToggleTask = dinoVm::togglePlanTask,
                                onDeleteTask = dinoVm::deletePlanTask,
                                onGenerateAiPlan = dinoVm::generateAiStudyPlan
                            )
                        }
                        DinoRoute.ANALYTICS -> {
                            BackHandler { route = DinoRoute.HUB }
                            AnalyticsScreen(
                                profile = profile,
                                attempts = attempts,
                                completedTasks = studyPlans.count { it.completed }
                            )
                        }
                        DinoRoute.SETTINGS -> {
                            BackHandler { route = DinoRoute.HUB }
                            SettingsAndMemoryScreen(
                                profile = profile,
                                darkTheme = darkTheme,
                                onToggleTheme = onSetDarkTheme,
                                onSavePreferences = dinoVm::updatePreferences,
                                onClearMemory = dinoVm::clearLearningMemory,
                                onSignOut = {
                                    signOutFromGoogle(credentialManager, scope) {}
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun rememberIsOnline(context: Context): Boolean {
    val cm = remember(context) {
        context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
    }
    var online by remember {
        val cap = cm.getNetworkCapabilities(cm.activeNetwork)
        mutableStateOf(cap?.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) == true)
    }
    DisposableEffect(cm) {
        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) { online = true }
            override fun onLost(network: Network) { online = false }
        }
        val request = NetworkRequest.Builder()
            .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
            .build()
        runCatching { cm.registerNetworkCallback(request, callback) }
        onDispose { runCatching { cm.unregisterNetworkCallback(callback) } }
    }
    return online
}
