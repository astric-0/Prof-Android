package com.example.overlay

import android.annotation.SuppressLint
import android.view.MotionEvent
import android.view.View
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.OpenInFull
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.data.AskMode
import com.example.data.MessageDoc
import com.example.data.ProfDoc
import com.example.data.SessionDoc
import com.example.ui.components.PersonaAvatar
import com.example.ui.components.ProfMarkdownView
import com.example.ui.theme.ProfColors
import com.example.ui.theme.StatusAgain
import com.example.ui.theme.contrastOnAccent
import com.example.ui.theme.parseProfAccent

/**
 * Facebook Messenger-style floating mini chat window rendered inside the system overlay service.
 * Features per-bubble close buttons, zero-drift raw-coordinate horizontal/vertical/corner resizing,
 * S/M/L presets, spring entrance animations, and animated typing indicator.
 */
@Composable
fun MiniChatWindowContent(
    sessions: List<SessionDoc>,
    pinnedIds: List<String>,
    activeSessionId: String?,
    draftProfId: String = "dev",
    allProfs: List<ProfDoc>,
    messages: List<MessageDoc>,
    streamingMessageId: String?,
    streamingText: String?,
    isStreaming: Boolean,
    accentColor: Color,
    fontScale: Float = 1.0f,
    imeVisible: Boolean = false,
    onSelectSession: (String) -> Unit,
    onRemoveBubble: (String) -> Unit,
    onCreateNewSession: (profId: String) -> Unit,
    onSendMessage: (text: String, mode: AskMode) -> Unit,
    onStopStreaming: () -> Unit,
    onMinimize: () -> Unit,
    onExpandToApp: () -> Unit,
    onCloseOverlay: () -> Unit,
    onRawResizeStart: () -> Unit = {},
    onRawResizeMove: (totalDxPx: Float, totalDyPx: Float, allowX: Boolean, allowY: Boolean) -> Unit = { _, _, _, _ -> },
    onRawResizeEnd: () -> Unit = {},
    onCyclePresetSize: () -> Unit = {},
    sizePresetLabel: String = "M",
    modifier: Modifier = Modifier
) {
    val palette = ProfColors.current
    val onAccent = contrastOnAccent(accentColor)
    var inputText by remember { mutableStateOf("") }
    var showNewChatBar by remember { mutableStateOf(false) }

    // Smooth spring entrance on open
    var entered by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { entered = true }

    val bubbleSessions = remember(sessions, pinnedIds, activeSessionId) {
        val byId = sessions.associateBy { it.id }
        val nonEmptyFilter: (SessionDoc) -> Boolean = {
            !it.archived && (!(it.title.isBlank() || it.title == "New session") || it.id == activeSessionId)
        }
        val ordered = pinnedIds.mapNotNull { byId[it] }.filter(nonEmptyFilter).toMutableList()
        if (activeSessionId != null && ordered.none { it.id == activeSessionId }) {
            byId[activeSessionId]?.takeIf(nonEmptyFilter)?.let { ordered.add(it) }
        }
        if (ordered.isEmpty()) {
            ordered.addAll(sessions.filter(nonEmptyFilter).take(4))
        }
        ordered.takeLast(8)
    }

    val activeSession = if (activeSessionId != null) {
        sessions.firstOrNull { it.id == activeSessionId }
    } else {
        null
    }
    val activeProf = remember(activeSession, draftProfId, allProfs) {
        val id = activeSession?.profId ?: draftProfId
        allProfs.firstOrNull { it.id.equals(id, ignoreCase = true) } ?: allProfs.firstOrNull()
    }

    AnimatedVisibility(
        visible = entered,
        enter = fadeIn(tween(180)) + scaleIn(
            initialScale = 0.88f,
            animationSpec = spring(dampingRatio = 0.76f, stiffness = Spring.StiffnessMedium)
        ),
        exit = fadeOut(tween(120)) + scaleOut(targetScale = 0.90f),
        modifier = modifier.fillMaxSize()
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            Surface(
                color = palette.bgApp,
                shape = RoundedCornerShape(22.dp),
                modifier = Modifier
                    .fillMaxSize()
                    .shadow(20.dp, RoundedCornerShape(22.dp))
                    .border(1.2.dp, accentColor.copy(alpha = 0.55f), RoundedCornerShape(22.dp))
            ) {
                Column(modifier = Modifier.fillMaxSize()) {
                    // Top Messenger-style bubble switcher bar with per-bubble close X badge
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(palette.bgSidebar)
                            .padding(start = 10.dp, end = 2.dp, top = 6.dp, bottom = 6.dp)
                    ) {
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            items(bubbleSessions, key = { it.id }) { session ->
                                val isActive = session.id == activeSession?.id
                                val prof = allProfs.firstOrNull { it.id.equals(session.profId, ignoreCase = true) }
                                Box(
                                    modifier = Modifier
                                        .size(width = 46.dp, height = 46.dp)
                                        .animateItem(
                                            fadeInSpec = tween(180),
                                            fadeOutSpec = tween(140)
                                        )
                                ) {
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier
                                            .size(if (isActive) 39.dp else 34.dp)
                                            .align(Alignment.CenterStart)
                                            .clip(CircleShape)
                                            .background(palette.bgCard)
                                            .border(
                                                width = if (isActive) 2.5.dp else 1.dp,
                                                color = if (isActive) accentColor else palette.borderMain,
                                                shape = CircleShape
                                            )
                                            .clickable { onSelectSession(session.id) }
                                    ) {
                                        PersonaAvatar(prof = prof, size = if (isActive) 33.dp else 30.dp)
                                    }

                                    // Per-bubble close X button (works on ANY single bubble!)
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier
                                            .align(Alignment.TopEnd)
                                            .size(18.dp)
                                            .clip(CircleShape)
                                            .background(palette.bgCard)
                                            .border(1.dp, palette.borderMain, CircleShape)
                                            .clickable { onRemoveBubble(session.id) }
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.Close,
                                            contentDescription = "Close ${session.title} bubble",
                                            tint = palette.textMuted,
                                            modifier = Modifier.size(10.dp)
                                        )
                                    }
                                }
                            }

                            item(key = "mini_add_bubble") {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .size(34.dp)
                                        .clip(CircleShape)
                                        .background(accentColor.copy(alpha = 0.16f))
                                        .border(1.dp, accentColor.copy(alpha = 0.5f), CircleShape)
                                        .clickable { showNewChatBar = !showNewChatBar }
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Add,
                                        contentDescription = "New session",
                                        tint = accentColor,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }

                        IconButton(onClick = onExpandToApp) {
                            Icon(
                                imageVector = Icons.Outlined.OpenInFull,
                                contentDescription = "Open in full app",
                                tint = palette.textMain,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        IconButton(onClick = onMinimize) {
                            Icon(
                                imageVector = Icons.Outlined.Remove,
                                contentDescription = "Minimize to bubble",
                                tint = palette.textMuted,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        IconButton(onClick = onCloseOverlay) {
                            Icon(
                                imageVector = Icons.Outlined.Close,
                                contentDescription = "Close all floating bubbles",
                                tint = palette.textMuted,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }

                    // Active session subtitle row + size preset toggle
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(palette.bgSidebar.copy(alpha = 0.7f))
                            .padding(horizontal = 12.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = activeSession?.title?.ifBlank { "New session" } ?: "Prof Mini Chat",
                            style = MaterialTheme.typography.labelLarge,
                            color = palette.textMain,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = activeProf?.name ?: "Prof",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = accentColor
                        )
                        Spacer(Modifier.width(8.dp))
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(palette.bgCard)
                                .border(1.dp, palette.borderMain, RoundedCornerShape(6.dp))
                                .clickable { onCyclePresetSize() }
                                .padding(horizontal = 7.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = sizePresetLabel,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = palette.textMuted
                            )
                        }
                    }

                    // Expandable quick new-session picker
                    AnimatedVisibility(visible = showNewChatBar) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(palette.bgMuted.copy(alpha = 0.7f))
                                .horizontalScroll(rememberScrollState())
                                .padding(horizontal = 12.dp, vertical = 8.dp)
                        ) {
                            Text("New:", fontSize = 11.sp, color = palette.textMuted)
                            allProfs.take(4).forEach { prof ->
                                val pAccent = parseProfAccent(prof.accent, accentColor)
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(999.dp))
                                        .background(palette.bgCard)
                                        .border(1.dp, pAccent.copy(alpha = 0.55f), RoundedCornerShape(999.dp))
                                        .clickable {
                                            showNewChatBar = false
                                            onCreateNewSession(prof.id)
                                        }
                                        .padding(horizontal = 10.dp, vertical = 5.dp)
                                ) {
                                    PersonaAvatar(prof = prof, size = 18.dp)
                                    Text(prof.name, fontSize = 11.sp, fontWeight = FontWeight.Medium, color = palette.textMain)
                                }
                            }
                        }
                    }

                    HorizontalDivider(color = palette.borderMain)

                    // Live chat messages (tapping empty space minimizes back to bubble)
                    val emptyTapSource = remember { MutableInteractionSource() }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .clipToBounds()
                            .clickable(
                                interactionSource = emptyTapSource,
                                indication = null,
                                onClick = onMinimize
                            )
                    ) {
                        key(activeSessionId ?: "__draft__") {
                            if (messages.isEmpty() && !isStreaming) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center,
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .clickable(
                                            interactionSource = remember { MutableInteractionSource() },
                                            indication = null,
                                            onClick = onMinimize
                                        )
                                        .padding(20.dp)
                                ) {
                                    PersonaAvatar(prof = activeProf, size = 44.dp, showRing = true)
                                    Spacer(Modifier.height(8.dp))
                                    Text(
                                        text = "Quick chat with ${activeProf?.name ?: "Prof"}",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = palette.textMain
                                    )
                                    Text(
                                        text = "Ask anything right over your current app.",
                                        fontSize = 11.sp,
                                        color = palette.textMuted
                                    )
                                }
                            } else {
                                val listState = rememberLazyListState()
                                LaunchedEffect(messages.size, streamingText?.length, imeVisible) {
                                    if (messages.isNotEmpty()) {
                                        listState.animateScrollToItem(messages.lastIndex)
                                    }
                                }
                                LazyColumn(
                                    state = listState,
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .background(palette.bgApp)
                                        .clickable(
                                            interactionSource = remember { MutableInteractionSource() },
                                            indication = null,
                                            onClick = onMinimize
                                        )
                                ) {
                                    items(messages, key = { it.id }) { msg ->
                                        val isStreamingThis = isStreaming && streamingMessageId == msg.id
                                        if (msg.role == "user") {
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .animateItem(
                                                        fadeInSpec = tween(180),
                                                        placementSpec = null,
                                                        fadeOutSpec = null
                                                    ),
                                                horizontalArrangement = Arrangement.End
                                            ) {
                                                Surface(
                                                    color = accentColor.copy(alpha = 0.18f),
                                                    shape = RoundedCornerShape(14.dp, 4.dp, 14.dp, 14.dp),
                                                    modifier = Modifier
                                                        .widthIn(max = 320.dp)
                                                        .border(
                                                            1.dp,
                                                            accentColor.copy(alpha = 0.35f),
                                                            RoundedCornerShape(14.dp, 4.dp, 14.dp, 14.dp)
                                                        )
                                                ) {
                                                    Text(
                                                        text = msg.content,
                                                        fontSize = (12.5f * fontScale).sp,
                                                        lineHeight = (18f * fontScale).sp,
                                                        color = palette.textMain,
                                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                                                    )
                                                }
                                            }
                                        } else {
                                            val displayBody = if (isStreamingThis) (streamingText ?: msg.content) else msg.content
                                            Column(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .animateItem(
                                                        fadeInSpec = tween(180),
                                                        placementSpec = null,
                                                        fadeOutSpec = null
                                                    )
                                                    .clip(RoundedCornerShape(4.dp, 14.dp, 14.dp, 14.dp))
                                                    .background(palette.bgCard)
                                                    .border(
                                                        1.dp,
                                                        palette.borderMain,
                                                        RoundedCornerShape(4.dp, 14.dp, 14.dp, 14.dp)
                                                    )
                                                    .padding(10.dp),
                                                verticalArrangement = Arrangement.spacedBy(4.dp)
                                            ) {
                                                if (!msg.error.isNullOrBlank()) {
                                                    Text(msg.error, color = StatusAgain, fontSize = 11.sp)
                                                } else if (displayBody.isBlank() && isStreamingThis) {
                                                    MiniTypingDots(color = accentColor)
                                                } else {
                                                    ProfMarkdownView(
                                                        markdown = displayBody,
                                                        fontScale = (0.90f * fontScale).coerceIn(0.50f, 1.75f),
                                                        accent = accentColor
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Compact quick chips + composer
                    HorizontalDivider(color = palette.borderMain)
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(palette.bgSidebar)
                            .padding(start = 10.dp, end = 16.dp, top = 6.dp, bottom = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState())
                        ) {
                            val quickActions = remember(messages.size) {
                                if (messages.isEmpty()) {
                                    listOf(
                                        "ELI5" to Pair("Explain simply like I'm new to this.", AskMode.EXPLAIN),
                                        "Quiz me" to Pair("Give me a quick 3-question quiz.", AskMode.QUIZ)
                                    )
                                } else {
                                    listOf(
                                        "TL;DR" to Pair("Summarize the key takeaway in 3 tight bullets.", AskMode.EXPLAIN),
                                        "Quiz" to Pair("Quiz me on what we just covered.", AskMode.QUIZ),
                                        "Aside" to Pair("Quick side question: ", AskMode.ASIDE)
                                    )
                                }
                            }
                            quickActions.forEach { (label, pair) ->
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(999.dp))
                                        .background(palette.bgCard)
                                        .border(1.dp, palette.borderMain, RoundedCornerShape(999.dp))
                                        .clickable {
                                            if (pair.second == AskMode.ASIDE) {
                                                inputText = pair.first
                                            } else if (!isStreaming) {
                                                onSendMessage(pair.first, pair.second)
                                            }
                                        }
                                        .padding(horizontal = 10.dp, vertical = 4.dp)
                                ) {
                                    Text(label, fontSize = 11.sp, color = accentColor, fontWeight = FontWeight.Medium)
                                }
                            }
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            OutlinedTextField(
                                value = inputText,
                                onValueChange = { inputText = it },
                                placeholder = { Text("Ask ${activeProf?.name ?: "Prof"}…", fontSize = 12.sp) },
                                singleLine = false,
                                maxLines = 3,
                                shape = RoundedCornerShape(14.dp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedContainerColor = palette.bgApp,
                                    unfocusedContainerColor = palette.bgApp,
                                    focusedBorderColor = accentColor,
                                    unfocusedBorderColor = palette.borderMain
                                ),
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                                keyboardActions = KeyboardActions(
                                    onSend = {
                                        val trimmed = inputText.trim()
                                        if (trimmed.isNotEmpty() && !isStreaming) {
                                            inputText = ""
                                            onSendMessage(trimmed, AskMode.EXPLAIN)
                                        }
                                    }
                                ),
                                modifier = Modifier.weight(1f)
                            )

                            AnimatedContent(
                                targetState = isStreaming,
                                transitionSpec = {
                                    (scaleIn(spring(stiffness = Spring.StiffnessMedium)) + fadeIn()) togetherWith
                                        (scaleOut() + fadeOut())
                                },
                                label = "mini_send_stop"
                            ) { streamingNow ->
                                if (streamingNow) {
                                    IconButton(
                                        onClick = onStopStreaming,
                                        colors = IconButtonDefaults.iconButtonColors(
                                            containerColor = StatusAgain,
                                            contentColor = Color.White
                                        ),
                                        modifier = Modifier.size(44.dp)
                                    ) {
                                        Icon(Icons.Rounded.Stop, contentDescription = "Stop", modifier = Modifier.size(18.dp))
                                    }
                                } else {
                                    IconButton(
                                        enabled = inputText.isNotBlank(),
                                        onClick = {
                                            val trimmed = inputText.trim()
                                            if (trimmed.isNotEmpty()) {
                                                inputText = ""
                                                onSendMessage(trimmed, AskMode.EXPLAIN)
                                            }
                                        },
                                        colors = IconButtonDefaults.iconButtonColors(
                                            containerColor = accentColor,
                                            contentColor = onAccent,
                                            disabledContainerColor = palette.bgMuted,
                                            disabledContentColor = palette.textMuted
                                        ),
                                        modifier = Modifier.size(44.dp)
                                    ) {
                                        Icon(
                                            Icons.AutoMirrored.Rounded.Send,
                                            contentDescription = "Send",
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 1. RIGHT-EDGE HORIZONTAL RESIZE GRIP (↔ raw screen coordinates — zero drift!)
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .width(20.dp)
                    .height(92.dp)
            ) {
                Box(
                    modifier = Modifier
                        .width(4.dp)
                        .height(44.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .background(accentColor.copy(alpha = 0.65f))
                )
                RawTouchResizeOverlay(
                    allowX = true,
                    allowY = false,
                    onStart = onRawResizeStart,
                    onMove = onRawResizeMove,
                    onEnd = onRawResizeEnd,
                    modifier = Modifier.fillMaxSize()
                )
            }

            // 2. BOTTOM-EDGE VERTICAL RESIZE GRIP (↕ raw screen coordinates — zero drift!)
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .width(96.dp)
                    .height(14.dp)
            ) {
                Box(
                    modifier = Modifier
                        .width(44.dp)
                        .height(4.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .background(accentColor.copy(alpha = 0.65f))
                )
                RawTouchResizeOverlay(
                    allowX = false,
                    allowY = true,
                    onStart = onRawResizeStart,
                    onMove = onRawResizeMove,
                    onEnd = onRawResizeEnd,
                    modifier = Modifier.fillMaxSize()
                )
            }

            // 3. BOTTOM-RIGHT CORNER 2D RESIZE GRIP (⤢ raw screen coordinates — zero drift!)
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .size(32.dp)
            ) {
                Canvas(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(6.dp)
                ) {
                    val stroke = 2.2.dp.toPx()
                    val color = accentColor.copy(alpha = 0.80f)
                    drawLine(
                        color = color,
                        start = Offset(size.width * 0.42f, size.height),
                        end = Offset(size.width, size.height * 0.42f),
                        strokeWidth = stroke,
                        cap = StrokeCap.Round
                    )
                    drawLine(
                        color = color,
                        start = Offset(size.width * 0.74f, size.height),
                        end = Offset(size.width, size.height * 0.74f),
                        strokeWidth = stroke,
                        cap = StrokeCap.Round
                    )
                }
                RawTouchResizeOverlay(
                    allowX = true,
                    allowY = true,
                    onStart = onRawResizeStart,
                    onMove = onRawResizeMove,
                    onEnd = onRawResizeEnd,
                    modifier = Modifier.fillMaxSize()
                )
            }
        }
    }
}

/**
 * Native View touch interceptor reading absolute rawX/rawY screen coordinates so resizing
 * a WindowManager overlay horizontally or vertically never suffers coordinate feedback jitter.
 */
@SuppressLint("ClickableViewAccessibility")
@Composable
private fun RawTouchResizeOverlay(
    allowX: Boolean,
    allowY: Boolean,
    onStart: () -> Unit,
    onMove: (totalDxPx: Float, totalDyPx: Float, allowX: Boolean, allowY: Boolean) -> Unit,
    onEnd: () -> Unit,
    modifier: Modifier = Modifier
) {
    val latestOnStart by rememberUpdatedState(onStart)
    val latestOnMove by rememberUpdatedState(onMove)
    val latestOnEnd by rememberUpdatedState(onEnd)

    AndroidView(
        factory = { ctx ->
            View(ctx).apply {
                var downRawX = 0f
                var downRawY = 0f
                setOnTouchListener { _, event ->
                    when (event.actionMasked) {
                        MotionEvent.ACTION_DOWN -> {
                            downRawX = event.rawX
                            downRawY = event.rawY
                            latestOnStart()
                            true
                        }
                        MotionEvent.ACTION_MOVE -> {
                            latestOnMove(
                                event.rawX - downRawX,
                                event.rawY - downRawY,
                                allowX,
                                allowY
                            )
                            true
                        }
                        MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                            latestOnEnd()
                            true
                        }
                        else -> false
                    }
                }
            }
        },
        modifier = modifier
    )
}

@Composable
private fun MiniTypingDots(color: Color) {
    val transition = rememberInfiniteTransition(label = "mini_typing")
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
        modifier = Modifier.padding(vertical = 4.dp, horizontal = 2.dp)
    ) {
        repeat(3) { index ->
            val offsetY by transition.animateFloat(
                initialValue = 0f,
                targetValue = -5f,
                animationSpec = infiniteRepeatable(
                    animation = tween(durationMillis = 420, delayMillis = index * 120),
                    repeatMode = RepeatMode.Reverse
                ),
                label = "dot_$index"
            )
            Box(
                modifier = Modifier
                    .size(6.dp)
                    .graphicsLayer { translationY = offsetY * density }
                    .background(color.copy(alpha = 0.85f), CircleShape)
            )
        }
    }
}
