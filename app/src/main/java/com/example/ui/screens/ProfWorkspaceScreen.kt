package com.example.ui.screens

import android.Manifest
import android.app.Activity
import android.content.ContextWrapper
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CallSplit
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.KeyboardArrowUp
import androidx.compose.material.icons.outlined.MenuBook
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.Undo
import androidx.compose.material.icons.outlined.ViewSidebar
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.VerticalDivider
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.credentials.CredentialManager
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.R
import com.example.data.AskMode
import com.example.data.DefaultProfs
import com.example.data.DockSide
import com.example.data.MessageDoc
import com.example.data.ProfDoc
import com.example.data.ProfThemeMode
import com.example.data.ProtocolParser
import com.example.data.SessionDoc
import com.example.data.UiState
import com.example.firebase.signOutFromProf
import com.example.overlay.ChatHeadOverlayService
import com.example.overlay.OverlayPermissionHelper
import com.example.ui.components.AddCustomProfSheet
import com.example.ui.components.BubbleSessionPickerSheet
import com.example.ui.components.ComposerBar
import com.example.ui.components.CorrectionCornerCard
import com.example.ui.components.LessonDetailPane
import com.example.ui.components.PersonaAvatar
import com.example.ui.components.ProfArchitectSheet
import com.example.ui.components.ProfMarkdownView
import com.example.ui.components.QuizScoreBadgeCard
import com.example.ui.components.SettingsSheet
import com.example.ui.components.SidebarPane
import com.example.ui.components.VisibilityBar
import com.example.ui.theme.FrauncesFontFamily
import com.example.ui.theme.ProfColors
import com.example.ui.theme.ProfTheme
import com.example.ui.theme.StatusAgain
import com.example.ui.theme.parseProfAccent
import com.example.ui.theme.resolveAccentColor
import com.example.viewmodel.ProfViewModel
import com.example.viewmodel.StreamingTurnState
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfWorkspaceScreen(
    viewModel: ProfViewModel,
    userEmail: String?
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember { CredentialManager.create(context) }

    val prefs by viewModel.preferences.collectAsState()
    val sessionsState by viewModel.sessionsState.collectAsState()
    val messagesState by viewModel.activeMessages.collectAsState()
    val lessonsState by viewModel.lessonsState.collectAsState()
    val customProfs by viewModel.customProfsState.collectAsState()
    val activeSessionId by viewModel.activeSessionId.collectAsState()
    val openTabIds by viewModel.openTabIds.collectAsState()
    val streamingTurn by viewModel.streamingTurn.collectAsState()
    val selectedLessonSlug by viewModel.selectedLessonSlug.collectAsState()
    val pendingForkUndo by viewModel.pendingForkUndo.collectAsState()
    val notice by viewModel.notice.collectAsState()
    val composerMode by viewModel.composerMode.collectAsState()
    val localProfOverride by viewModel.localProfOverride.collectAsState()
    val localSettings by viewModel.localSettings.collectAsState()

    val allProfs = remember(customProfs) { DefaultProfs.mergeWithCustom(customProfs) }
    val sessions = (sessionsState as? UiState.Success)?.data ?: emptyList()
    val lessons = (lessonsState as? UiState.Success)?.data ?: emptyList()
    val messages = (messagesState as? UiState.Success)?.data ?: emptyList()

    val activeSession = sessions.firstOrNull { it.id == activeSessionId }
    val activeProf = remember(activeSession, localProfOverride, allProfs) {
        val targetId = localProfOverride ?: activeSession?.profId ?: "dev"
        allProfs.firstOrNull { it.id.equals(targetId, ignoreCase = true) } ?: allProfs.first()
    }
    val selectedLesson = remember(lessons, selectedLessonSlug) {
        lessons.firstOrNull { it.id == selectedLessonSlug }
    }
    val today = remember { ProtocolParser.todayIso() }
    val dueLesson = remember(lessons, today) { lessons.firstOrNull { it.isDueOn(today) } }

    val themeMode = ProfThemeMode.fromWire(prefs.theme)
    val dockSide = DockSide.fromWire(prefs.dockSide)
    val activeProfAccent = parseProfAccent(activeProf.accent)
    val accentColor = remember(context, themeMode, localSettings.accentMode, localSettings.customAccentHex, activeProf.accent) {
        resolveAccentColor(
            context = context,
            isDark = themeMode != ProfThemeMode.LIGHT,
            accentMode = localSettings.accentMode,
            customHex = localSettings.customAccentHex,
            activeProfAccentHex = activeProf.accent
        )
    }

    var inputText by remember { mutableStateOf("") }
    var showSettings by remember { mutableStateOf(false) }
    var showAddProf by remember { mutableStateOf(false) }
    var showProfArchitect by remember { mutableStateOf(false) }
    var architectTargetProf by remember { mutableStateOf<ProfDoc?>(null) }
    var showBubblePicker by remember { mutableStateOf(false) }
    var showQuickControls by remember { mutableStateOf(false) } // Collapsible, closed by default!
    var showSidebarTablet by remember { mutableStateOf(true) }
    var showLessonPane by remember { mutableStateOf(false) }
    var showOverlayPermissionDialog by remember { mutableStateOf(false) }
    var hasOverlayPermission by remember { mutableStateOf(OverlayPermissionHelper.canDrawOverlays(context)) }
    val drawerState = rememberDrawerState(DrawerValue.Closed)
    val snackbarHostState = remember { SnackbarHostState() }
    val lifecycleOwner = LocalLifecycleOwner.current

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) {
        // Start overlay service quietly hidden while Prof is open; it appears once minimized/closed.
        if (OverlayPermissionHelper.canDrawOverlays(context)) {
            ChatHeadOverlayService.start(context, activeSessionId, appInForeground = true)
        }
    }

    fun startOverlayBubblesFlow() {
        if (!OverlayPermissionHelper.canDrawOverlays(context)) {
            showOverlayPermissionDialog = true
            return
        }
        viewModel.setOverlayBubblesEnabled(true)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            ChatHeadOverlayService.start(context, activeSessionId, appInForeground = true)
        }
        viewModel.showNotice("Bubble ready — it appears when you minimize or close Prof.")
    }

    fun toggleOverlayBubbles(enable: Boolean) {
        if (enable) {
            startOverlayBubblesFlow()
        } else {
            viewModel.setOverlayBubblesEnabled(false)
            ChatHeadOverlayService.stop(context)
            viewModel.showNotice("Overlay bubbles turned off.")
        }
    }

    DisposableEffect(lifecycleOwner, localSettings.overlayBubblesEnabled, activeSessionId) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START, Lifecycle.Event.ON_RESUME -> {
                    val granted = OverlayPermissionHelper.canDrawOverlays(context)
                    hasOverlayPermission = granted
                    if (granted && localSettings.overlayBubblesEnabled) {
                        ChatHeadOverlayService.start(context, activeSessionId, appInForeground = true)
                        ChatHeadOverlayService.setAppInForeground(context, true)
                    } else {
                        ChatHeadOverlayService.setAppInForeground(context, true)
                    }
                }
                Lifecycle.Event.ON_STOP -> {
                    if (localSettings.overlayBubblesEnabled && OverlayPermissionHelper.canDrawOverlays(context)) {
                        ChatHeadOverlayService.setAppInForeground(context, false)
                    }
                }
                else -> {}
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val hostView = LocalView.current
    DisposableEffect(context, localSettings.immersiveFullscreen) {
        val activity = generateSequence(context) { (it as? ContextWrapper)?.baseContext }
            .filterIsInstance<Activity>()
            .firstOrNull()
        val window = activity?.window
        if (window != null) {
            val controller = WindowCompat.getInsetsController(window, hostView)
            controller.systemBarsBehavior =
                WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            if (localSettings.immersiveFullscreen) {
                controller.hide(WindowInsetsCompat.Type.statusBars())
            } else {
                controller.show(WindowInsetsCompat.Type.statusBars())
            }
        }
        onDispose {
            if (window != null && localSettings.immersiveFullscreen) {
                WindowCompat.getInsetsController(window, hostView)
                    .show(WindowInsetsCompat.Type.statusBars())
            }
        }
    }

    LaunchedEffect(notice) {
        notice?.let { n ->
            snackbarHostState.showSnackbar(n.message)
            viewModel.clearNotice()
        }
    }

    BackHandler(enabled = drawerState.isOpen || showLessonPane || showQuickControls) {
        when {
            drawerState.isOpen -> scope.launch { drawerState.close() }
            showQuickControls -> showQuickControls = false
            showLessonPane -> showLessonPane = false
        }
    }

    ProfTheme(
        themeMode = themeMode,
        accentColor = accentColor,
        fontChoice = localSettings.fontChoice
    ) {
        val palette = ProfColors.current

        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .background(palette.bgApp)
        ) {
            val isMediumTablet = maxWidth >= 720.dp
            val isExpandedTablet = maxWidth >= 1024.dp

            val sidebarContent: @Composable () -> Unit = {
                SidebarPane(
                    sessions = sessions,
                    lessons = lessons,
                    allProfs = allProfs,
                    activeSessionId = activeSessionId,
                    selectedLessonSlug = selectedLessonSlug,
                    onSelectSession = { sid ->
                        viewModel.selectSession(sid)
                        if (!isMediumTablet) scope.launch { drawerState.close() }
                    },
                    onNewSession = { profId ->
                        viewModel.createNewSession(profId)
                        if (!isMediumTablet) scope.launch { drawerState.close() }
                    },
                    onArchiveSession = viewModel::setSessionArchived,
                    onDeleteSession = viewModel::deleteSession,
                    onSelectLesson = { lesson ->
                        viewModel.selectLesson(lesson.id)
                        showLessonPane = true
                        if (!isMediumTablet) scope.launch { drawerState.close() }
                    },
                    onReviewLesson = { lesson ->
                        viewModel.startReviewTab(lesson)
                        if (!isMediumTablet) scope.launch { drawerState.close() }
                    },
                    onResumeLesson = { lesson ->
                        viewModel.resumeLessonTab(lesson)
                        if (!isMediumTablet) scope.launch { drawerState.close() }
                    },
                    onOpenSettings = {
                        showSettings = true
                        if (!isMediumTablet) scope.launch { drawerState.close() }
                    },
                    onOpenAddProf = {
                        showAddProf = true
                        if (!isMediumTablet) scope.launch { drawerState.close() }
                    },
                    onOpenProfDesigner = { target ->
                        architectTargetProf = target
                        showProfArchitect = true
                        if (!isMediumTablet) scope.launch { drawerState.close() }
                    },
                    modifier = Modifier.width(if (isExpandedTablet) 290.dp else 270.dp)
                )
            }

            val mainChatContent: @Composable (Modifier) -> Unit = { chatModifier ->
                Scaffold(
                    containerColor = palette.bgApp,
                    contentWindowInsets = WindowInsets(0, 0, 0, 0),
                    snackbarHost = { SnackbarHost(snackbarHostState) },
                    modifier = chatModifier
                ) { _ ->
                    Box(modifier = Modifier.fillMaxSize()) {
                        Column(modifier = Modifier.fillMaxSize()) {
                            // Ultra-slim single-row header for active session (draws edge-to-edge behind status bar)
                            SlimSessionHeader(
                                isTablet = isMediumTablet,
                                immersiveFullscreen = localSettings.immersiveFullscreen,
                                activeSession = activeSession,
                                activeProf = activeProf,
                                accentColor = accentColor,
                                pinnedCount = openTabIds.size.coerceAtLeast(if (activeSession != null) 1 else 0),
                                quickControlsExpanded = showQuickControls,
                                hasLinkedLesson = selectedLesson != null,
                                onMenuClick = {
                                    if (isMediumTablet) showSidebarTablet = !showSidebarTablet
                                    else scope.launch { drawerState.open() }
                                },
                                onOpenBubblePicker = { showBubblePicker = true },
                                onToggleQuickControls = { showQuickControls = !showQuickControls },
                                onToggleLessonPane = { showLessonPane = !showLessonPane },
                                onOpenSettings = { showSettings = true }
                            )

                            // Collapsible Quick Controls Strip with crisp spring animation (collapsed by default!)
                            AnimatedVisibility(
                                visible = showQuickControls,
                                enter = expandVertically(
                                    animationSpec = spring(dampingRatio = 0.82f, stiffness = Spring.StiffnessMediumLow)
                                ) + fadeIn(animationSpec = tween(180)),
                                exit = shrinkVertically(
                                    animationSpec = spring(stiffness = Spring.StiffnessMedium)
                                ) + fadeOut(animationSpec = tween(140))
                            ) {
                                VisibilityBar(
                                    overlayBubblesEnabled = localSettings.overlayBubblesEnabled && hasOverlayPermission,
                                    immersiveFullscreen = localSettings.immersiveFullscreen,
                                    autoFork = prefs.autoFork,
                                    replyLength = prefs.replyLength.toInt(),
                                    accentColor = accentColor,
                                    dockSide = dockSide,
                                    isTablet = isMediumTablet,
                                    onToggleOverlayBubbles = {
                                        toggleOverlayBubbles(!(localSettings.overlayBubblesEnabled && hasOverlayPermission))
                                    },
                                    onToggleImmersiveFullscreen = {
                                        viewModel.setImmersiveFullscreen(!localSettings.immersiveFullscreen)
                                    },
                                    onToggleAutoFork = { viewModel.setAutoFork(!prefs.autoFork) },
                                    onReplyLengthChange = { viewModel.setReplyLength(it) },
                                    onToggleDockSide = {
                                        viewModel.setDockSide(if (dockSide == DockSide.LEFT) DockSide.RIGHT else DockSide.LEFT)
                                    }
                                )
                            }

                            // Undo Fork Banner
                            AnimatedVisibility(
                                visible = pendingForkUndo != null,
                                enter = expandVertically(spring(stiffness = Spring.StiffnessMediumLow)) + fadeIn(),
                                exit = shrinkVertically() + fadeOut()
                            ) {
                                pendingForkUndo?.let { undo ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .background(accentColor.copy(alpha = 0.14f))
                                            .padding(horizontal = 14.dp, vertical = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Icon(
                                                Icons.Outlined.CallSplit,
                                                contentDescription = null,
                                                tint = accentColor,
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Text(
                                                text = "Branched \"${undo.forkTitle}\" to a bubble",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = palette.textMain,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        Row {
                                            TextButton(onClick = viewModel::undoPendingFork) {
                                                Icon(Icons.Outlined.Undo, contentDescription = null, modifier = Modifier.size(15.dp))
                                                Spacer(Modifier.size(4.dp))
                                                Text("Undo", fontSize = 12.sp)
                                            }
                                            IconButton(onClick = viewModel::dismissForkUndo) {
                                                Icon(Icons.Outlined.Close, contentDescription = "Dismiss", modifier = Modifier.size(16.dp))
                                            }
                                        }
                                    }
                                }
                            }

                            // Chat Feed
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxWidth()
                                    .clipToBounds()
                            ) {
                                key(activeSessionId ?: "__draft__") {
                                    when {
                                        sessionsState is UiState.Loading || messagesState is UiState.Loading -> {
                                            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                                CircularProgressIndicator(color = accentColor)
                                            }
                                        }
                                        sessionsState is UiState.Error -> {
                                            ErrorPlaceholder(message = (sessionsState as UiState.Error).message)
                                        }
                                        messages.isEmpty() && streamingTurn == null -> {
                                            EmptyWelcomeState(
                                                allProfs = allProfs,
                                                activeProf = activeProf,
                                                isTablet = isMediumTablet,
                                                onPickStarter = { profId, prompt ->
                                                    viewModel.setLocalProfOverride(profId)
                                                    viewModel.sendPrompt(prompt, AskMode.EXPLAIN)
                                                }
                                            )
                                        }
                                        else -> {
                                            val listState = rememberLazyListState()
                                            LaunchedEffect(messages.size, streamingTurn?.displayText?.length) {
                                                if (messages.isNotEmpty()) {
                                                    listState.animateScrollToItem(messages.lastIndex)
                                                }
                                            }
                                            LazyColumn(
                                                state = listState,
                                                contentPadding = PaddingValues(
                                                    horizontal = if (isMediumTablet) 28.dp else 14.dp,
                                                    vertical = 14.dp
                                                ),
                                                verticalArrangement = Arrangement.spacedBy(14.dp),
                                                modifier = Modifier
                                                    .fillMaxSize()
                                                    .background(palette.bgApp)
                                            ) {
                                                itemsIndexed(messages, key = { _, m -> m.id }) { _, msg ->
                                                    val isStreamingThis =
                                                        streamingTurn?.sessionId == activeSessionId &&
                                                            streamingTurn?.messageId == msg.id
                                                    Box(
                                                        contentAlignment = Alignment.Center,
                                                        modifier = Modifier
                                                            .fillMaxWidth()
                                                            .animateItem(
                                                                fadeInSpec = tween(180),
                                                                placementSpec = null,
                                                                fadeOutSpec = null
                                                            )
                                                    ) {
                                                        MessageBubble(
                                                            message = msg,
                                                            streaming = if (isStreamingThis) streamingTurn else null,
                                                            allProfs = allProfs,
                                                            fontScale = localSettings.fontScale,
                                                            onRetry = { viewModel.retryFailedTurn(msg) },
                                                            onOpenFork = { forkId -> viewModel.selectSession(forkId) },
                                                            onGradeQuiz = { quality -> viewModel.gradeQuiz(msg, quality) },
                                                            modifier = Modifier.widthIn(max = 780.dp)
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }

                            // Composer with dynamic contextual chips + inline length chip
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(palette.bgApp)
                            ) {
                                ComposerBar(
                                    inputText = inputText,
                                    onInputChange = { inputText = it },
                                    composerMode = composerMode,
                                    onModeSelected = viewModel::setComposerMode,
                                    activeProf = activeProf,
                                    allProfs = allProfs,
                                    messages = messages,
                                    replyLength = prefs.replyLength.toInt(),
                                    onReplyLengthChange = viewModel::setReplyLength,
                                    isStreaming = streamingTurn != null,
                                    onSelectProf = { profId ->
                                        val sid = activeSessionId
                                        if (sid != null) viewModel.switchSessionProf(sid, profId)
                                        else viewModel.setLocalProfOverride(profId)
                                    },
                                    onSend = { text, mode ->
                                        inputText = ""
                                        viewModel.sendPrompt(text, mode)
                                    },
                                    onStop = viewModel::stopStreaming,
                                    onClipExplain = { clipped ->
                                        if (clipped.isBlank()) {
                                            viewModel.showNotice("Clipboard is empty — copy text first to use Clip.")
                                        } else {
                                            viewModel.sendPrompt("Explain this copied snippet clearly:\n\n$clipped", AskMode.EXPLAIN)
                                        }
                                    },
                                    modifier = Modifier.widthIn(max = 820.dp)
                                )
                            }
                        }
                    }
                }
            }

            if (isMediumTablet) {
                Row(modifier = Modifier.fillMaxSize()) {
                    if (dockSide == DockSide.LEFT && showSidebarTablet) {
                        sidebarContent()
                        VerticalDivider(color = palette.borderMain)
                    }
                    mainChatContent(Modifier.weight(1f))
                    if (isExpandedTablet && showLessonPane && selectedLesson != null) {
                        VerticalDivider(color = palette.borderMain)
                        val lessonProf = allProfs.firstOrNull { it.id.equals(selectedLesson.profId, ignoreCase = true) }
                        LessonDetailPane(
                            lesson = selectedLesson,
                            prof = lessonProf,
                            fontScale = localSettings.fontScale,
                            onClose = { showLessonPane = false },
                            onReview = { viewModel.startReviewTab(selectedLesson) },
                            onResume = { viewModel.resumeLessonTab(selectedLesson) },
                            onGrade = { q -> viewModel.gradeLessonDirect(selectedLesson, q) },
                            onDelete = { viewModel.deleteLesson(selectedLesson.id); showLessonPane = false },
                            modifier = Modifier.width(340.dp)
                        )
                    }
                    if (dockSide == DockSide.RIGHT && showSidebarTablet) {
                        VerticalDivider(color = palette.borderMain)
                        sidebarContent()
                    }
                }
            } else {
                ModalNavigationDrawer(
                    drawerState = drawerState,
                    drawerContent = {
                        ModalDrawerSheet(drawerContainerColor = palette.bgSidebar) {
                            sidebarContent()
                        }
                    }
                ) {
                    mainChatContent(Modifier.fillMaxSize())
                }
            }

            if (!isExpandedTablet && showLessonPane && selectedLesson != null) {
                ModalBottomSheet(
                    onDismissRequest = { showLessonPane = false },
                    containerColor = palette.bgSidebar
                ) {
                    val lessonProf = allProfs.firstOrNull { it.id.equals(selectedLesson.profId, ignoreCase = true) }
                    Box(modifier = Modifier.height(540.dp)) {
                        LessonDetailPane(
                            lesson = selectedLesson,
                            prof = lessonProf,
                            fontScale = localSettings.fontScale,
                            onClose = { showLessonPane = false },
                            onReview = { showLessonPane = false; viewModel.startReviewTab(selectedLesson) },
                            onResume = { showLessonPane = false; viewModel.resumeLessonTab(selectedLesson) },
                            onGrade = { q -> viewModel.gradeLessonDirect(selectedLesson, q) },
                            onDelete = { viewModel.deleteLesson(selectedLesson.id); showLessonPane = false }
                        )
                    }
                }
            }

            if (showBubblePicker) {
                BubbleSessionPickerSheet(
                    sessions = sessions,
                    pinnedIds = openTabIds,
                    allProfs = allProfs,
                    dueLesson = dueLesson,
                    onDismiss = { showBubblePicker = false },
                    onCreateNew = { profId -> viewModel.createNewSession(profId) },
                    onTogglePin = { sid -> viewModel.toggleBubblePin(sid) },
                    onOpenSession = { sid -> viewModel.selectSession(sid) },
                    onDeleteSession = { sid -> viewModel.deleteSession(sid) },
                    onForkAside = { viewModel.forkQuickAside() },
                    onPinRecentTop3 = { viewModel.pinRecentBubbles() },
                    onReviewDueLesson = { lesson -> viewModel.startReviewTab(lesson) }
                )
            }

            if (showOverlayPermissionDialog) {
                AlertDialog(
                    onDismissRequest = { showOverlayPermissionDialog = false },
                    containerColor = palette.bgCard,
                    title = { Text("Keep bubbles over other apps", color = palette.textMain) },
                    text = {
                        Text(
                            text = "To let Prof's chat bubbles stay on screen when you close the app and open a mini chat window (like Messenger), Android requires the \"Display over other apps\" permission.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.textMuted
                        )
                    },
                    dismissButton = {
                        TextButton(onClick = { showOverlayPermissionDialog = false }) {
                            Text("Not now")
                        }
                    },
                    confirmButton = {
                        Button(
                            onClick = {
                                showOverlayPermissionDialog = false
                                viewModel.setOverlayBubblesEnabled(true)
                                OverlayPermissionHelper.openOverlayPermissionSettings(context)
                            },
                            modifier = Modifier.testTag("open_overlay_settings_button")
                        ) {
                            Text("Open Settings")
                        }
                    }
                )
            }

            if (showSettings) {
                SettingsSheet(
                    prefs = prefs,
                    localSettings = localSettings,
                    allProfs = allProfs,
                    customProfs = customProfs,
                    hasOverlayPermission = hasOverlayPermission,
                    activeProfAccent = activeProfAccent,
                    userEmail = userEmail,
                    onDismiss = { showSettings = false },
                    onSetTheme = viewModel::setTheme,
                    onSetAccentMode = viewModel::setAccentMode,
                    onPickCustomAccentHex = viewModel::setCustomAccentHex,
                    onSetFontChoice = viewModel::setFontChoice,
                    onSetFontScale = viewModel::setFontScale,
                    onSetImmersiveFullscreen = viewModel::setImmersiveFullscreen,
                    onSetReplyLength = viewModel::setReplyLength,
                    onToggleOverlayBubbles = { enable -> toggleOverlayBubbles(enable) },
                    onRequestOverlayPermission = { showOverlayPermissionDialog = true },
                    onSetAutoFork = viewModel::setAutoFork,
                    onSetDefaultProf = viewModel::setDefaultProf,
                    onSetDockSide = viewModel::setDockSide,
                    onDeleteCustomProf = viewModel::deleteCustomProf,
                    onOpenProfDesigner = { target ->
                        architectTargetProf = target
                        showProfArchitect = true
                    },
                    onSignOut = {
                        ChatHeadOverlayService.stop(context)
                        signOutFromProf(credentialManager = credentialManager, scope = scope)
                    }
                )
            }

            if (showProfArchitect) {
                ProfArchitectSheet(
                    targetProf = architectTargetProf,
                    onDismiss = {
                        showProfArchitect = false
                        architectTargetProf = null
                    },
                    onSwitchToManualForm = {
                        showProfArchitect = false
                        architectTargetProf = null
                        showAddProf = true
                    },
                    onApplyDraft = { draft ->
                        viewModel.saveCustomProf(
                            id = draft.id,
                            name = draft.name,
                            title = draft.title,
                            accent = draft.accent,
                            description = draft.description,
                            keywordsRaw = draft.keywords.joinToString(", "),
                            systemHint = draft.systemHint
                        )
                    }
                )
            }

            if (showAddProf) {
                AddCustomProfSheet(
                    onDismiss = { showAddProf = false },
                    onSave = { name, title, accent, desc, kw, hint ->
                        viewModel.saveCustomProf(
                            id = "",
                            name = name,
                            title = title,
                            accent = accent,
                            description = desc,
                            keywordsRaw = kw,
                            systemHint = hint
                        )
                    }
                )
            }
        }
    }
}

/**
 * Compact, single-row header that takes minimal vertical space.
 * Tapping the session title pill opens the Bubble Session Picker;
 * tapping the Tune icon expands/collapses the quick controls strip.
 */
private sealed class TopBarCutoutMode {
    data object None : TopBarCutoutMode()
    data class CenterSplit(
        val leftWingWidthPx: Int,
        val gapWidthPx: Int,
        val topPaddingPx: Int,
        val minBarHeightPx: Int
    ) : TopBarCutoutMode()
    data class StartPad(val padPx: Int, val minBarHeightPx: Int) : TopBarCutoutMode()
    data class EndPad(val padPx: Int, val minBarHeightPx: Int) : TopBarCutoutMode()
    data class BelowNotch(val topPaddingPx: Int) : TopBarCutoutMode()
}

@Composable
private fun SlimSessionHeader(
    isTablet: Boolean,
    immersiveFullscreen: Boolean,
    activeSession: SessionDoc?,
    activeProf: ProfDoc,
    accentColor: Color,
    pinnedCount: Int,
    quickControlsExpanded: Boolean,
    hasLinkedLesson: Boolean,
    onMenuClick: () -> Unit,
    onOpenBubblePicker: () -> Unit,
    onToggleQuickControls: () -> Unit,
    onToggleLessonPane: () -> Unit,
    onOpenSettings: () -> Unit
) {
    val palette = ProfColors.current
    val accent = accentColor
    val view = LocalView.current
    val density = LocalDensity.current
    val config = LocalConfiguration.current

    var headerLeftPx by remember { mutableIntStateOf(0) }
    var headerTopPx by remember { mutableIntStateOf(0) }
    var headerWidthPx by remember { mutableIntStateOf(0) }

    val chevronRotation by animateFloatAsState(
        targetValue = if (quickControlsExpanded) 180f else 0f,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMediumLow),
        label = "chevron_rotation"
    )

    // Compute exact real-world DisplayCutout clearance when in immersive fullscreen mode.
    val cutoutMode = remember(
        immersiveFullscreen,
        headerLeftPx,
        headerTopPx,
        headerWidthPx,
        config.orientation,
        config.screenWidthDp
    ) {
        if (!immersiveFullscreen || headerWidthPx <= 0) {
            return@remember TopBarCutoutMode.None
        }
        val cutout = ViewCompat.getRootWindowInsets(view)?.displayCutout
            ?: return@remember TopBarCutoutMode.None
        val gapBufferPx = with(density) { 8.dp.roundToPx() }
        val minWingPx = with(density) { 104.dp.roundToPx() }
        val defaultBarPx = with(density) { 46.dp.roundToPx() }
        val edgeSnapPx = with(density) { 28.dp.roundToPx() }

        val headerRightPx = headerLeftPx + headerWidthPx
        val checkBottomPx = headerTopPx + maxOf(defaultBarPx, cutout.safeInsetTop + with(density) { 12.dp.roundToPx() })

        val intersecting = cutout.boundingRects.filter { rect ->
            rect.width() > 0 &&
                rect.height() > 0 &&
                rect.top < checkBottomPx &&
                rect.bottom > headerTopPx &&
                rect.right > headerLeftPx &&
                rect.left < headerRightPx
        }
        if (intersecting.isEmpty()) {
            // No physical cutout overlaps this bar (e.g., tablet, or sidebar shifted it clear).
            return@remember TopBarCutoutMode.None
        }

        val unionLeft = intersecting.minOf { it.left }
        val unionRight = intersecting.maxOf { it.right }
        val unionTop = intersecting.minOf { it.top }
        val unionBottom = intersecting.maxOf { it.bottom }

        val localLeft = (unionLeft - headerLeftPx).coerceIn(0, headerWidthPx)
        val localRight = (unionRight - headerLeftPx).coerceIn(0, headerWidthPx)
        val safeLeft = (localLeft - gapBufferPx).coerceAtLeast(0)
        val safeRight = (localRight + gapBufferPx).coerceAtMost(headerWidthPx)
        val cutoutBandHeightPx = (unionBottom - headerTopPx).coerceAtLeast(0)
        val centeredMinHeightPx = maxOf(defaultBarPx, (unionBottom - unionTop) + with(density) { 8.dp.roundToPx() })
        val topAlignOffsetPx = (unionTop - headerTopPx - with(density) { 4.dp.roundToPx() }).coerceAtLeast(0)

        when {
            localLeft <= edgeSnapPx && (headerWidthPx - safeRight) >= minWingPx -> {
                TopBarCutoutMode.StartPad(padPx = safeRight, minBarHeightPx = centeredMinHeightPx)
            }
            (headerWidthPx - localRight) <= edgeSnapPx && safeLeft >= minWingPx -> {
                TopBarCutoutMode.EndPad(padPx = headerWidthPx - safeLeft, minBarHeightPx = centeredMinHeightPx)
            }
            safeLeft >= minWingPx && (headerWidthPx - safeRight) >= minWingPx -> {
                TopBarCutoutMode.CenterSplit(
                    leftWingWidthPx = safeLeft,
                    gapWidthPx = (safeRight - safeLeft).coerceAtLeast(0),
                    topPaddingPx = topAlignOffsetPx,
                    minBarHeightPx = centeredMinHeightPx
                )
            }
            else -> {
                // Extra-wide notch where splitting leaves wings too cramped — sit cleanly just underneath.
                TopBarCutoutMode.BelowNotch(topPaddingPx = cutoutBandHeightPx + with(density) { 4.dp.roundToPx() })
            }
        }
    }

    val leftWingContent: @Composable (Modifier) -> Unit = { wingModifier ->
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = wingModifier
        ) {
            IconButton(onClick = onMenuClick, modifier = Modifier.testTag("toggle_sidebar_button")) {
                Icon(
                    imageVector = if (isTablet) Icons.Outlined.ViewSidebar else Icons.Rounded.Menu,
                    contentDescription = "Toggle sidebar",
                    tint = palette.textMain,
                    modifier = Modifier.size(20.dp)
                )
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(10.dp))
                    .clickable(onClick = onOpenBubblePicker)
                    .padding(horizontal = 4.dp, vertical = 4.dp)
                    .testTag("active_session_pill")
            ) {
                PersonaAvatar(prof = activeProf, size = 22.dp, showRing = true)
                Spacer(Modifier.width(6.dp))
                AnimatedContent(
                    targetState = activeSession?.title?.ifBlank { "New session" } ?: "Prof",
                    transitionSpec = {
                        (fadeIn(tween(180)) + slideInVertically { it / 3 }) togetherWith fadeOut(tween(120))
                    },
                    label = "header_title_swap",
                    modifier = Modifier.weight(1f, fill = false)
                ) { titleText ->
                    Text(
                        text = titleText,
                        style = MaterialTheme.typography.titleSmall,
                        color = palette.textMain,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (pinnedCount > 1) {
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = "· $pinnedCount",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = accent
                    )
                }
            }
        }
    }

    val rightWingContent: @Composable (Modifier) -> Unit = { wingModifier ->
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.End,
            modifier = wingModifier
        ) {
            IconButton(onClick = onToggleQuickControls, modifier = Modifier.testTag("toggle_quick_controls")) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Outlined.Tune,
                        contentDescription = "Toggle controls",
                        tint = if (quickControlsExpanded) accent else palette.textMuted,
                        modifier = Modifier.size(18.dp)
                    )
                    Icon(
                        imageVector = Icons.Outlined.KeyboardArrowDown,
                        contentDescription = null,
                        tint = if (quickControlsExpanded) accent else palette.textMuted,
                        modifier = Modifier
                            .size(14.dp)
                            .rotate(chevronRotation)
                    )
                }
            }

            if (hasLinkedLesson) {
                IconButton(onClick = onToggleLessonPane, modifier = Modifier.testTag("toggle_lesson_pane")) {
                    Icon(
                        Icons.Outlined.MenuBook,
                        contentDescription = "Open lesson note",
                        tint = accent,
                        modifier = Modifier.size(19.dp)
                    )
                }
            }

            IconButton(onClick = onOpenSettings, modifier = Modifier.testTag("header_settings_button")) {
                Icon(
                    Icons.Outlined.Settings,
                    contentDescription = "Settings",
                    tint = palette.textMuted,
                    modifier = Modifier.size(19.dp)
                )
            }
        }
    }

    Surface(
        color = palette.bgSidebar,
        modifier = Modifier
            .fillMaxWidth()
            .then(if (immersiveFullscreen) Modifier else Modifier.statusBarsPadding())
            .onGloballyPositioned { coords ->
                val pos = coords.positionInWindow()
                headerLeftPx = pos.x.toInt()
                headerTopPx = pos.y.toInt()
                headerWidthPx = coords.size.width
            }
    ) {
        when (val mode = cutoutMode) {
            is TopBarCutoutMode.CenterSplit -> {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = with(density) { mode.topPaddingPx.toDp() })
                        .heightIn(min = with(density) { mode.minBarHeightPx.toDp() })
                ) {
                    leftWingContent(Modifier.width(with(density) { mode.leftWingWidthPx.toDp() }))
                    Spacer(Modifier.width(with(density) { mode.gapWidthPx.toDp() }))
                    rightWingContent(Modifier.weight(1f))
                }
            }
            is TopBarCutoutMode.StartPad -> {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = with(density) { mode.padPx.toDp() }, end = 4.dp)
                        .heightIn(min = with(density) { mode.minBarHeightPx.toDp() })
                ) {
                    leftWingContent(Modifier.weight(1f))
                    rightWingContent(Modifier)
                }
            }
            is TopBarCutoutMode.EndPad -> {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 4.dp, end = with(density) { mode.padPx.toDp() })
                        .heightIn(min = with(density) { mode.minBarHeightPx.toDp() })
                ) {
                    leftWingContent(Modifier.weight(1f))
                    rightWingContent(Modifier)
                }
            }
            is TopBarCutoutMode.BelowNotch -> {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = with(density) { mode.topPaddingPx.toDp() }, start = 4.dp, end = 4.dp)
                        .height(48.dp)
                ) {
                    leftWingContent(Modifier.weight(1f))
                    rightWingContent(Modifier)
                }
            }
            TopBarCutoutMode.None -> {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .padding(horizontal = 4.dp)
                ) {
                    leftWingContent(Modifier.weight(1f))
                    rightWingContent(Modifier)
                }
            }
        }
    }
    HorizontalDivider(color = palette.borderMain)
}

@Composable
private fun MessageBubble(
    message: MessageDoc,
    streaming: StreamingTurnState?,
    allProfs: List<ProfDoc>,
    fontScale: Float,
    onRetry: () -> Unit,
    onOpenFork: (String) -> Unit,
    onGradeQuiz: (com.example.data.ReviewQuality) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = ProfColors.current
    val prof = allProfs.firstOrNull { it.id.equals(message.profId, ignoreCase = true) }
    val accent = MaterialTheme.colorScheme.primary

    if (message.role == "user") {
        Column(
            modifier = modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.End,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Surface(
                color = accent.copy(alpha = 0.16f),
                shape = RoundedCornerShape(16.dp, 4.dp, 16.dp, 16.dp),
                modifier = Modifier
                    .widthIn(max = 560.dp)
                    .border(1.dp, accent.copy(alpha = 0.35f), RoundedCornerShape(16.dp, 4.dp, 16.dp, 16.dp))
            ) {
                Text(
                    text = message.content,
                    fontSize = (13.5f * fontScale).sp,
                    lineHeight = (20f * fontScale).sp,
                    color = palette.textMain,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                )
            }
            if (message.corrections.isNotEmpty()) {
                CorrectionCornerCard(
                    corrections = message.corrections,
                    modifier = Modifier.widthIn(max = 560.dp)
                )
            }
        }
    } else {
        val displayBody = streaming?.displayText ?: message.content
        Column(
            modifier = modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                PersonaAvatar(prof = prof, size = 26.dp, showRing = true)
                Text(
                    text = prof?.name ?: "Prof",
                    style = MaterialTheme.typography.titleSmall,
                    color = accent
                )
                if (streaming != null) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(12.dp),
                        strokeWidth = 1.5.dp,
                        color = accent
                    )
                    if (streaming.writingLesson) {
                        Text(
                            text = "Writing lesson note…",
                            style = MaterialTheme.typography.labelMedium,
                            color = palette.textMuted
                        )
                    }
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(4.dp, 16.dp, 16.dp, 16.dp))
                    .background(palette.bgCard)
                    .border(1.dp, palette.borderMain, RoundedCornerShape(4.dp, 16.dp, 16.dp, 16.dp))
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                when {
                    !message.error.isNullOrBlank() -> {
                        Text(
                            text = message.error,
                            color = StatusAgain,
                            style = MaterialTheme.typography.bodySmall
                        )
                        Button(onClick = onRetry) {
                            Icon(Icons.Outlined.Refresh, contentDescription = null, modifier = Modifier.size(15.dp))
                            Spacer(Modifier.size(4.dp))
                            Text("Retry")
                        }
                    }
                    displayBody.isBlank() && streaming != null -> {
                        TypingDotsIndicator(color = accent)
                    }
                    else -> {
                        ProfMarkdownView(
                            markdown = displayBody,
                            fontScale = fontScale,
                            accent = accent
                        )
                    }
                }

                if (!message.forkId.isNullOrBlank()) {
                    TextButton(onClick = { onOpenFork(message.forkId) }) {
                        Icon(Icons.Outlined.CallSplit, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.size(4.dp))
                        Text("Open forked bubble")
                    }
                }

                val score = message.reviewScore?.toInt()
                val of = message.reviewOf?.toInt()
                if (score != null && of != null && of > 0) {
                    QuizScoreBadgeCard(
                        score = score,
                        of = of,
                        selectedQuality = message.reviewQuality,
                        onGrade = onGradeQuiz
                    )
                }
            }
        }
    }
}

@Composable
private fun EmptyWelcomeState(
    allProfs: List<ProfDoc>,
    activeProf: ProfDoc,
    isTablet: Boolean,
    onPickStarter: (profId: String, prompt: String) -> Unit
) {
    val palette = ProfColors.current
    val starters = listOf(
        Triple("dev", "Git rebase vs merge", "Explain git rebase vs merge with a diagram and gotchas."),
        Triple("phil", "The Trolley Problem", "Walk me through Kant, Mill, and Scanlon on the trolley problem."),
        Triple("ric", "Reading Song Subtext", "How do I read a song's emotional turn (the volta) and abstract metaphors?")
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 24.dp, vertical = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier
                .widthIn(max = 680.dp)
                .fillMaxWidth()
                .height(if (isTablet) 190.dp else 140.dp)
                .clip(RoundedCornerShape(20.dp))
        ) {
            Image(
                painter = painterResource(id = R.drawable.img_prof_hero),
                contentDescription = "Prof study hero banner",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            listOf(Color.Transparent, palette.bgApp.copy(alpha = 0.88f))
                        )
                    )
            )
            Column(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(16.dp)
            ) {
                Text(
                    text = "What are we learning today?",
                    fontFamily = FrauncesFontFamily,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = if (isTablet) 26.sp else 21.sp,
                    color = palette.textMain
                )
                Text(
                    text = "Pick a professor or ask anything—Prof auto-routes to Dev, Phil, or Ric.",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textMuted
                )
            }
        }

        Spacer(Modifier.height(18.dp))

        if (isTablet) {
            Row(
                modifier = Modifier
                    .widthIn(max = 760.dp)
                    .fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                starters.forEach { (profId, title, prompt) ->
                    val p = allProfs.firstOrNull { it.id == profId } ?: activeProf
                    StarterCard(
                        prof = p,
                        title = title,
                        subtitle = prompt,
                        onClick = { onPickStarter(profId, prompt) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        } else {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                starters.forEach { (profId, title, prompt) ->
                    val p = allProfs.firstOrNull { it.id == profId } ?: activeProf
                    StarterCard(
                        prof = p,
                        title = title,
                        subtitle = prompt,
                        onClick = { onPickStarter(profId, prompt) },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    }
}

@Composable
private fun StarterCard(
    prof: ProfDoc,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = ProfColors.current
    val accent = parseProfAccent(prof.accent)
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(palette.bgCard)
            .border(1.dp, palette.borderMain, RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            PersonaAvatar(prof = prof, size = 28.dp, showRing = true)
            Text(prof.name, style = MaterialTheme.typography.titleSmall, color = accent)
            Spacer(Modifier.weight(1f))
            Icon(Icons.Outlined.AutoAwesome, contentDescription = null, tint = accent, modifier = Modifier.size(15.dp))
        }
        Text(title, style = MaterialTheme.typography.titleMedium, color = palette.textMain)
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodySmall,
            color = palette.textMuted,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun TypingDotsIndicator(color: Color) {
    val transition = rememberInfiniteTransition(label = "workspace_typing_dots")
    Row(
        horizontalArrangement = Arrangement.spacedBy(5.dp),
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.padding(vertical = 4.dp)
    ) {
        repeat(3) { index ->
            val offsetY by transition.animateFloat(
                initialValue = 0f,
                targetValue = -5f,
                animationSpec = infiniteRepeatable(
                    animation = tween(durationMillis = 420, delayMillis = index * 120),
                    repeatMode = RepeatMode.Reverse
                ),
                label = "typing_dot_$index"
            )
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .graphicsLayer { translationY = offsetY }
                    .background(color.copy(alpha = 0.78f), androidx.compose.foundation.shape.CircleShape)
            )
        }
    }
}

@Composable
private fun ErrorPlaceholder(message: String) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = message,
            color = StatusAgain,
            style = MaterialTheme.typography.bodyMedium
        )
    }
}
