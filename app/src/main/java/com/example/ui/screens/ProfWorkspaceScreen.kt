package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import androidx.compose.material.icons.outlined.BubbleChart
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.credentials.CredentialManager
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
import com.example.ui.components.AddCustomProfSheet
import com.example.ui.components.BubbleSessionPickerSheet
import com.example.ui.components.ChatBubbleOverlay
import com.example.ui.components.ComposerBar
import com.example.ui.components.CorrectionCornerCard
import com.example.ui.components.LessonDetailPane
import com.example.ui.components.PersonaAvatar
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
    val bubblesEnabled by viewModel.bubblesEnabled.collectAsState()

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
    val accentColor = parseProfAccent(activeProf.accent)

    var inputText by remember { mutableStateOf("") }
    var showSettings by remember { mutableStateOf(false) }
    var showAddProf by remember { mutableStateOf(false) }
    var showBubblePicker by remember { mutableStateOf(false) }
    var showQuickControls by remember { mutableStateOf(false) } // Collapsible, closed by default!
    var showSidebarTablet by remember { mutableStateOf(true) }
    var showLessonPane by remember { mutableStateOf(false) }
    val drawerState = rememberDrawerState(DrawerValue.Closed)
    val snackbarHostState = remember { SnackbarHostState() }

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

    ProfTheme(themeMode = themeMode, accentColor = accentColor) {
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
                    modifier = Modifier.width(if (isExpandedTablet) 290.dp else 270.dp)
                )
            }

            val mainChatContent: @Composable (Modifier) -> Unit = { chatModifier ->
                Scaffold(
                    containerColor = palette.bgApp,
                    snackbarHost = { SnackbarHost(snackbarHostState) },
                    modifier = chatModifier
                ) { innerPadding ->
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(top = innerPadding.calculateTopPadding())
                    ) {
                        Column(modifier = Modifier.fillMaxSize()) {
                            // Ultra-slim single-row header for active session
                            SlimSessionHeader(
                                isTablet = isMediumTablet,
                                activeSession = activeSession,
                                activeProf = activeProf,
                                pinnedCount = openTabIds.size.coerceAtLeast(if (activeSession != null) 1 else 0),
                                bubblesEnabled = bubblesEnabled,
                                quickControlsExpanded = showQuickControls,
                                hasLinkedLesson = selectedLesson != null,
                                onMenuClick = {
                                    if (isMediumTablet) showSidebarTablet = !showSidebarTablet
                                    else scope.launch { drawerState.open() }
                                },
                                onOpenBubblePicker = {
                                    if (!bubblesEnabled) viewModel.setBubblesEnabled(true)
                                    showBubblePicker = true
                                },
                                onToggleQuickControls = { showQuickControls = !showQuickControls },
                                onToggleLessonPane = { showLessonPane = !showLessonPane },
                                onOpenSettings = { showSettings = true }
                            )

                            // Collapsible Quick Controls Strip (collapsed by default!)
                            AnimatedVisibility(visible = showQuickControls) {
                                VisibilityBar(
                                    bubblesEnabled = bubblesEnabled,
                                    autoFork = prefs.autoFork,
                                    replyLength = prefs.replyLength.toInt(),
                                    activeProf = activeProf,
                                    dockSide = dockSide,
                                    isTablet = isMediumTablet,
                                    onToggleBubbles = { viewModel.setBubblesEnabled(!bubblesEnabled) },
                                    onToggleAutoFork = { viewModel.setAutoFork(!prefs.autoFork) },
                                    onReplyLengthChange = { viewModel.setReplyLength(it) },
                                    onToggleDockSide = {
                                        viewModel.setDockSide(if (dockSide == DockSide.LEFT) DockSide.RIGHT else DockSide.LEFT)
                                    }
                                )
                            }

                            // Undo Fork Banner
                            AnimatedVisibility(visible = pendingForkUndo != null) {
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
                            ) {
                                when {
                                    sessionsState is UiState.Loading -> {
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
                                            modifier = Modifier.fillMaxSize()
                                        ) {
                                            itemsIndexed(messages, key = { _, m -> m.id }) { _, msg ->
                                                val isStreamingThis =
                                                    streamingTurn?.sessionId == activeSessionId &&
                                                        streamingTurn?.messageId == msg.id
                                                Box(
                                                    contentAlignment = Alignment.Center,
                                                    modifier = Modifier.fillMaxWidth()
                                                ) {
                                                    MessageBubble(
                                                        message = msg,
                                                        streaming = if (isStreamingThis) streamingTurn else null,
                                                        allProfs = allProfs,
                                                        fontScale = prefs.fontScale.toFloat(),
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

                        // Draggable Messenger-style floating session chat bubbles
                        if (bubblesEnabled && sessions.any { !it.archived }) {
                            ChatBubbleOverlay(
                                sessions = sessions,
                                pinnedIds = openTabIds,
                                activeSessionId = activeSessionId,
                                allProfs = allProfs,
                                isStreaming = streamingTurn != null,
                                streamingSessionId = streamingTurn?.sessionId,
                                dueLesson = dueLesson,
                                onSelectSession = viewModel::selectSession,
                                onUnpinSession = viewModel::closeTab,
                                onOpenPicker = { showBubblePicker = true },
                                onHideBubbles = { viewModel.setBubblesEnabled(false) }
                            )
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
                            fontScale = prefs.fontScale.toFloat(),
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
                            fontScale = prefs.fontScale.toFloat(),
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
                    onForkAside = { viewModel.forkQuickAside() },
                    onPinRecentTop3 = { viewModel.pinRecentBubbles() },
                    onReviewDueLesson = { lesson -> viewModel.startReviewTab(lesson) }
                )
            }

            if (showSettings) {
                SettingsSheet(
                    prefs = prefs,
                    allProfs = allProfs,
                    customProfs = customProfs,
                    bubblesEnabled = bubblesEnabled,
                    userEmail = userEmail,
                    onDismiss = { showSettings = false },
                    onSetTheme = viewModel::setTheme,
                    onSetFontScale = viewModel::setFontScale,
                    onSetReplyLength = viewModel::setReplyLength,
                    onSetBubblesEnabled = viewModel::setBubblesEnabled,
                    onSetAutoFork = viewModel::setAutoFork,
                    onSetDefaultProf = viewModel::setDefaultProf,
                    onSetDockSide = viewModel::setDockSide,
                    onDeleteCustomProf = viewModel::deleteCustomProf,
                    onSignOut = {
                        signOutFromProf(credentialManager = credentialManager, scope = scope)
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
@Composable
private fun SlimSessionHeader(
    isTablet: Boolean,
    activeSession: SessionDoc?,
    activeProf: ProfDoc,
    pinnedCount: Int,
    bubblesEnabled: Boolean,
    quickControlsExpanded: Boolean,
    hasLinkedLesson: Boolean,
    onMenuClick: () -> Unit,
    onOpenBubblePicker: () -> Unit,
    onToggleQuickControls: () -> Unit,
    onToggleLessonPane: () -> Unit,
    onOpenSettings: () -> Unit
) {
    val palette = ProfColors.current
    val accent = parseProfAccent(activeProf.accent)

    Surface(
        color = palette.bgSidebar,
        modifier = Modifier
            .fillMaxWidth()
            .statusBarsPadding()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onMenuClick, modifier = Modifier.testTag("toggle_sidebar_button")) {
                Icon(
                    imageVector = if (isTablet) Icons.Outlined.ViewSidebar else Icons.Rounded.Menu,
                    contentDescription = "Toggle sidebar",
                    tint = palette.textMain,
                    modifier = Modifier.size(20.dp)
                )
            }

            // Compact clickable active session indicator -> opens Bubble Picker
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(10.dp))
                    .clickable(onClick = onOpenBubblePicker)
                    .padding(horizontal = 6.dp, vertical = 4.dp)
                    .testTag("active_session_pill")
            ) {
                PersonaAvatar(prof = activeProf, size = 24.dp, showRing = true)
                Spacer(Modifier.width(8.dp))
                Text(
                    text = activeSession?.title?.ifBlank { "New session" } ?: "Prof",
                    style = MaterialTheme.typography.titleSmall,
                    color = palette.textMain,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                if (pinnedCount > 1) {
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = "· $pinnedCount",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = accent
                    )
                }
            }

            // Re-enable bubbles shortcut when hidden
            if (!bubblesEnabled) {
                IconButton(onClick = onOpenBubblePicker, modifier = Modifier.testTag("show_bubbles_button")) {
                    Icon(
                        Icons.Outlined.BubbleChart,
                        contentDescription = "Show session bubbles",
                        tint = accent,
                        modifier = Modifier.size(19.dp)
                    )
                }
            }

            // Collapsible Quick Controls toggle
            IconButton(onClick = onToggleQuickControls, modifier = Modifier.testTag("toggle_quick_controls")) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Outlined.Tune,
                        contentDescription = "Toggle controls",
                        tint = if (quickControlsExpanded) accent else palette.textMuted,
                        modifier = Modifier.size(18.dp)
                    )
                    Icon(
                        imageVector = if (quickControlsExpanded) Icons.Outlined.KeyboardArrowUp else Icons.Outlined.KeyboardArrowDown,
                        contentDescription = null,
                        tint = if (quickControlsExpanded) accent else palette.textMuted,
                        modifier = Modifier.size(14.dp)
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
    val accent = parseProfAccent(prof?.accent)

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
                    style = MaterialTheme.typography.bodyMedium,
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
                        Text(
                            text = "Thinking…",
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.textMuted
                        )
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
