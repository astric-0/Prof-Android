package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CallSplit
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.outlined.Quiz
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.LessonDoc
import com.example.data.ProfDoc
import com.example.data.ProtocolParser
import com.example.data.SessionDoc
import com.example.ui.theme.ProfColors
import com.example.ui.theme.StatusEasy
import com.example.ui.theme.WarningAmber
import com.example.ui.theme.parseProfAccent
import kotlin.math.roundToInt

/**
 * Draggable, edge-snapping Messenger-style floating chat bubbles for pinned sessions.
 * Tapping the collapsed head expands the stack with a `+` bubble to create new sessions,
 * pin sessions from history, or use smart quick choices.
 */
@Composable
fun ChatBubbleOverlay(
    sessions: List<SessionDoc>,
    pinnedIds: List<String>,
    activeSessionId: String?,
    allProfs: List<ProfDoc>,
    isStreaming: Boolean,
    streamingSessionId: String?,
    dueLesson: LessonDoc?,
    onSelectSession: (String) -> Unit,
    onUnpinSession: (String) -> Unit,
    onOpenPicker: () -> Unit,
    onHideBubbles: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = ProfColors.current
    val density = LocalDensity.current

    val pinnedSessions = remember(sessions, pinnedIds, activeSessionId) {
        val byId = sessions.associateBy { it.id }
        val ordered = pinnedIds.mapNotNull { byId[it] }.filter { !it.archived }.toMutableList()
        if (activeSessionId != null && ordered.none { it.id == activeSessionId }) {
            byId[activeSessionId]?.takeIf { !it.archived }?.let { ordered.add(it) }
        }
        ordered.takeLast(6)
    }

    var expanded by remember { mutableStateOf(false) }
    var snappedRight by remember { mutableStateOf(true) }
    var dragging by remember { mutableStateOf(false) }
    var dragOffsetX by remember { mutableFloatStateOf(0f) }
    var dragOffsetY by remember { mutableFloatStateOf(0f) }
    var verticalFraction by remember { mutableFloatStateOf(0.26f) }

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val containerW = constraints.maxWidth.toFloat()
        val containerH = constraints.maxHeight.toFloat()
        val bubbleSize = 50.dp
        val bubblePx = with(density) { bubbleSize.toPx() }
        val edgeMarginPx = with(density) { 10.dp.toPx() }
        val topMinPx = with(density) { 56.dp.toPx() }
        val bottomMaxPx = (containerH - with(density) { 180.dp.toPx() }).coerceAtLeast(topMinPx + 1f)

        val anchorX = if (snappedRight) containerW - bubblePx - edgeMarginPx else edgeMarginPx
        val anchorY = (topMinPx + (bottomMaxPx - topMinPx) * verticalFraction).coerceIn(topMinPx, bottomMaxPx)

        val animatedX by animateDpAsState(
            targetValue = with(density) { (if (dragging) dragOffsetX else anchorX).coerceIn(edgeMarginPx, (containerW - bubblePx - edgeMarginPx).coerceAtLeast(edgeMarginPx)).toDp() },
            animationSpec = if (dragging) spring(stiffness = Spring.StiffnessHigh) else spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMediumLow),
            label = "bubble_x"
        )
        val animatedY by animateDpAsState(
            targetValue = with(density) { (if (dragging) dragOffsetY else anchorY).coerceIn(topMinPx, bottomMaxPx).toDp() },
            animationSpec = if (dragging) spring(stiffness = Spring.StiffnessHigh) else spring(dampingRatio = 0.78f, stiffness = Spring.StiffnessMediumLow),
            label = "bubble_y"
        )

        // Tap-away scrim while expanded
        if (expanded) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.28f))
                    .clickable { expanded = false }
            )
        }

        val activeSession = pinnedSessions.firstOrNull { it.id == activeSessionId } ?: pinnedSessions.lastOrNull()
        val activeProf = allProfs.firstOrNull { it.id.equals(activeSession?.profId, ignoreCase = true) } ?: allProfs.firstOrNull()
        val activeAccent = parseProfAccent(activeProf?.accent)

        if (!expanded) {
            // Collapsed draggable floating head with subtle stacked ring peek
            Box(
                modifier = Modifier
                    .offset(x = animatedX, y = animatedY)
                    .pointerInput(containerW, containerH) {
                        detectDragGestures(
                            onDragStart = {
                                dragging = true
                                dragOffsetX = anchorX
                                dragOffsetY = anchorY
                            },
                            onDrag = { change, dragAmount ->
                                change.consume()
                                dragOffsetX += dragAmount.x
                                dragOffsetY += dragAmount.y
                            },
                            onDragEnd = {
                                dragging = false
                                snappedRight = (dragOffsetX + bubblePx / 2f) >= (containerW / 2f)
                                verticalFraction = ((dragOffsetY - topMinPx) / (bottomMaxPx - topMinPx)).coerceIn(0f, 1f)
                            },
                            onDragCancel = { dragging = false }
                        )
                    }
                    .testTag("chat_bubble_head")
            ) {
                // Stacked behind circle peek when multiple sessions are pinned
                if (pinnedSessions.size > 1) {
                    val behindProf = allProfs.firstOrNull {
                        it.id.equals(pinnedSessions[pinnedSessions.size - 2].profId, ignoreCase = true)
                    }
                    Box(
                        modifier = Modifier
                            .offset { IntOffset(if (snappedRight) -10 else 10, 6) }
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(palette.bgCard)
                            .border(2.dp, parseProfAccent(behindProf?.accent).copy(alpha = 0.7f), CircleShape)
                    )
                }

                // Main floating head
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(bubbleSize)
                        .shadow(elevation = 8.dp, shape = CircleShape)
                        .clip(CircleShape)
                        .background(palette.bgCard)
                        .border(2.5.dp, activeAccent, CircleShape)
                        .clickable { expanded = true }
                ) {
                    PersonaAvatar(prof = activeProf, size = 44.dp)
                }

                // Session count badge
                if (pinnedSessions.size > 1) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .align(if (snappedRight) Alignment.TopStart else Alignment.TopEnd)
                            .size(20.dp)
                            .background(activeAccent, CircleShape)
                            .border(1.5.dp, palette.bgApp, CircleShape)
                    ) {
                        Text(
                            text = "${pinnedSessions.size}",
                            color = Color.White,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                // Streaming / Due dot
                if (isStreaming || dueLesson != null) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .size(12.dp)
                            .background(if (isStreaming) StatusEasy else WarningAmber, CircleShape)
                            .border(1.5.dp, palette.bgApp, CircleShape)
                    )
                }
            }
        } else {
            // Expanded Messenger-style bubble column anchored cleanly on the chosen side
            Column(
                horizontalAlignment = if (snappedRight) Alignment.End else Alignment.Start,
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier
                    .align(if (snappedRight) Alignment.TopEnd else Alignment.TopStart)
                    .padding(top = 60.dp, start = 12.dp, end = 12.dp)
            ) {
                pinnedSessions.forEach { session ->
                    val isActive = session.id == activeSessionId
                    val prof = allProfs.firstOrNull { it.id.equals(session.profId, ignoreCase = true) }
                    val accent = parseProfAccent(prof?.accent)
                    val isTurnLive = isStreaming && streamingSessionId == session.id

                    AnimatedVisibility(
                        visible = true,
                        enter = fadeIn() + scaleIn(initialScale = 0.85f),
                        exit = fadeOut() + scaleOut(targetScale = 0.85f)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            if (snappedRight) {
                                BubbleLabelPill(
                                    title = session.title.ifBlank { "New session" },
                                    subtitle = buildString {
                                        append(prof?.name ?: session.profId)
                                        if (isTurnLive) append(" · Replying…")
                                        else if (!session.routeFrom.isNullOrBlank()) append(" · Fork")
                                    },
                                    accent = accent,
                                    isActive = isActive,
                                    onClick = {
                                        expanded = false
                                        onSelectSession(session.id)
                                    }
                                )
                            }

                            Box(modifier = Modifier.size(52.dp)) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .size(48.dp)
                                        .align(Alignment.Center)
                                        .shadow(if (isActive) 8.dp else 4.dp, CircleShape)
                                        .clip(CircleShape)
                                        .background(palette.bgCard)
                                        .border(
                                            width = if (isActive) 3.dp else 1.5.dp,
                                            color = if (isActive) accent else palette.borderMain,
                                            shape = CircleShape
                                        )
                                        .clickable {
                                            expanded = false
                                            onSelectSession(session.id)
                                        }
                                ) {
                                    PersonaAvatar(prof = prof, size = 42.dp)
                                }

                                if (pinnedSessions.size > 1) {
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier
                                            .align(Alignment.TopEnd)
                                            .minimumInteractiveComponentSize()
                                            .size(20.dp)
                                            .clip(CircleShape)
                                            .background(palette.bgCard)
                                            .border(1.dp, palette.borderMain, CircleShape)
                                            .clickable { onUnpinSession(session.id) }
                                    ) {
                                        Icon(
                                            Icons.Outlined.Close,
                                            contentDescription = "Remove bubble",
                                            tint = palette.textMuted,
                                            modifier = Modifier.size(11.dp)
                                        )
                                    }
                                }
                            }

                            if (!snappedRight) {
                                BubbleLabelPill(
                                    title = session.title.ifBlank { "New session" },
                                    subtitle = buildString {
                                        append(prof?.name ?: session.profId)
                                        if (isTurnLive) append(" · Replying…")
                                        else if (!session.routeFrom.isNullOrBlank()) append(" · Fork")
                                    },
                                    accent = accent,
                                    isActive = isActive,
                                    onClick = {
                                        expanded = false
                                        onSelectSession(session.id)
                                    }
                                )
                            }
                        }
                    }
                }

                // `+` Add Bubble (Create new / Pin from history / Smart choices)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (snappedRight) {
                        Surface(
                            color = palette.bgCard,
                            shape = RoundedCornerShape(999.dp),
                            shadowElevation = 4.dp,
                            modifier = Modifier
                                .border(1.dp, palette.borderMain, RoundedCornerShape(999.dp))
                                .clickable {
                                    expanded = false
                                    onOpenPicker()
                                }
                        ) {
                            Text(
                                text = "Add or pin session",
                                style = MaterialTheme.typography.labelLarge,
                                color = palette.textMain,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                            )
                        }
                    }
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(48.dp)
                            .shadow(6.dp, CircleShape)
                            .clip(CircleShape)
                            .background(activeAccent)
                            .clickable {
                                expanded = false
                                onOpenPicker()
                            }
                            .testTag("add_bubble_button")
                    ) {
                        Icon(
                            Icons.Rounded.Add,
                            contentDescription = "Add session bubble",
                            tint = Color.White,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                    if (!snappedRight) {
                        Surface(
                            color = palette.bgCard,
                            shape = RoundedCornerShape(999.dp),
                            shadowElevation = 4.dp,
                            modifier = Modifier
                                .border(1.dp, palette.borderMain, RoundedCornerShape(999.dp))
                                .clickable {
                                    expanded = false
                                    onOpenPicker()
                                }
                        ) {
                            Text(
                                text = "Add or pin session",
                                style = MaterialTheme.typography.labelLarge,
                                color = palette.textMain,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                            )
                        }
                    }
                }

                // Hide bubbles quick action
                TextButton(
                    onClick = {
                        expanded = false
                        onHideBubbles()
                    },
                    modifier = Modifier
                        .background(palette.bgCard.copy(alpha = 0.9f), RoundedCornerShape(999.dp))
                        .padding(horizontal = 4.dp)
                ) {
                    Icon(Icons.Outlined.VisibilityOff, contentDescription = null, modifier = Modifier.size(14.dp), tint = palette.textMuted)
                    Spacer(Modifier.width(4.dp))
                    Text("Hide bubbles", fontSize = 11.sp, color = palette.textMuted)
                }
            }
        }
    }
}

@Composable
private fun BubbleLabelPill(
    title: String,
    subtitle: String,
    accent: Color,
    isActive: Boolean,
    onClick: () -> Unit
) {
    val palette = ProfColors.current
    Surface(
        color = palette.bgCard,
        shape = RoundedCornerShape(12.dp),
        shadowElevation = 5.dp,
        modifier = Modifier
            .widthIn(max = 200.dp)
            .border(
                width = if (isActive) 1.5.dp else 1.dp,
                color = if (isActive) accent else palette.borderMain,
                shape = RoundedCornerShape(12.dp)
            )
            .clickable(onClick = onClick)
    ) {
        Column(modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelLarge,
                color = if (isActive) accent else palette.textMain,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                fontSize = 10.sp,
                color = palette.textMuted,
                maxLines = 1
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BubbleSessionPickerSheet(
    sessions: List<SessionDoc>,
    pinnedIds: List<String>,
    allProfs: List<ProfDoc>,
    dueLesson: LessonDoc?,
    onDismiss: () -> Unit,
    onCreateNew: (profId: String) -> Unit,
    onTogglePin: (sessionId: String) -> Unit,
    onOpenSession: (sessionId: String) -> Unit,
    onForkAside: () -> Unit,
    onPinRecentTop3: () -> Unit,
    onReviewDueLesson: (LessonDoc) -> Unit
) {
    val palette = ProfColors.current
    var query by remember { mutableStateOf("") }
    val today = remember { ProtocolParser.todayIso() }

    val filtered = remember(sessions, query) {
        sessions.filter { !it.archived }
            .filter {
                query.isBlank() ||
                    it.title.contains(query, ignoreCase = true) ||
                    it.tags.any { t -> t.contains(query, ignoreCase = true) }
            }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = palette.bgCard
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Session Bubbles", style = MaterialTheme.typography.headlineSmall, color = palette.textMain)
                TextButton(onClick = onDismiss) { Text("Done") }
            }

            // 1. Create New Session with chosen Prof
            Text("Start a new bubble", style = MaterialTheme.typography.labelMedium, color = palette.textMuted)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                allProfs.take(4).forEach { prof ->
                    val accent = parseProfAccent(prof.accent)
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(12.dp))
                            .background(accent.copy(alpha = 0.12f))
                            .border(1.dp, accent.copy(alpha = 0.4f), RoundedCornerShape(12.dp))
                            .clickable {
                                onCreateNew(prof.id)
                                onDismiss()
                            }
                            .padding(vertical = 10.dp)
                    ) {
                        PersonaAvatar(prof = prof, size = 34.dp, showRing = true)
                        Spacer(Modifier.height(4.dp))
                        Text(prof.name, style = MaterialTheme.typography.labelLarge, color = accent)
                    }
                }
            }

            // 2. Smart Quick Choices
            Text("Quick choices", style = MaterialTheme.typography.labelMedium, color = palette.textMuted)
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                if (dueLesson != null && dueLesson.isDueOn(today)) {
                    QuickChoiceRow(
                        icon = Icons.Outlined.Quiz,
                        accent = WarningAmber,
                        title = "Review due lesson: ${dueLesson.title}",
                        subtitle = "Opens a 3-question quiz bubble",
                        onClick = {
                            onReviewDueLesson(dueLesson)
                            onDismiss()
                        }
                    )
                }
                QuickChoiceRow(
                    icon = Icons.Outlined.CallSplit,
                    accent = MaterialTheme.colorScheme.primary,
                    title = "Branch quick aside bubble",
                    subtitle = "Explore a tangent without cluttering this chat",
                    onClick = {
                        onForkAside()
                        onDismiss()
                    }
                )
                QuickChoiceRow(
                    icon = Icons.Outlined.AutoAwesome,
                    accent = StatusEasy,
                    title = "Pin 3 most recent sessions",
                    subtitle = "Auto-fills your floating bubble stack",
                    onClick = {
                        onPinRecentTop3()
                        onDismiss()
                    }
                )
            }

            HorizontalDivider(color = palette.borderMain)

            // 3. Pin from History
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(Icons.Outlined.History, contentDescription = null, tint = palette.textMuted, modifier = Modifier.size(16.dp))
                Text("Pin from history", style = MaterialTheme.typography.labelMedium, color = palette.textMuted)
            }
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text("Search sessions…", fontSize = 12.sp) },
                leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null, modifier = Modifier.size(16.dp)) },
                singleLine = true,
                shape = RoundedCornerShape(10.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = palette.bgApp,
                    unfocusedContainerColor = palette.bgApp,
                    unfocusedBorderColor = palette.borderMain
                ),
                modifier = Modifier.fillMaxWidth()
            )

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(220.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                items(filtered, key = { it.id }) { session ->
                    val isPinned = session.id in pinnedIds
                    val prof = allProfs.firstOrNull { it.id.equals(session.profId, ignoreCase = true) }
                    val accent = parseProfAccent(prof?.accent)
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (isPinned) accent.copy(alpha = 0.10f) else palette.bgApp)
                            .border(1.dp, if (isPinned) accent.copy(alpha = 0.4f) else palette.borderMain, RoundedCornerShape(10.dp))
                            .clickable {
                                onOpenSession(session.id)
                                onDismiss()
                            }
                            .padding(horizontal = 10.dp, vertical = 8.dp)
                    ) {
                        PersonaAvatar(prof = prof, size = 30.dp)
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .padding(horizontal = 10.dp)
                        ) {
                            Text(
                                text = session.title.ifBlank { "New session" },
                                style = MaterialTheme.typography.titleSmall,
                                color = palette.textMain,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = prof?.name ?: session.profId,
                                fontSize = 11.sp,
                                color = palette.textMuted
                            )
                        }
                        Button(
                            onClick = { onTogglePin(session.id) },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (isPinned) palette.bgMuted else accent,
                                contentColor = if (isPinned) palette.textMain else Color.White
                            )
                        ) {
                            Icon(
                                imageVector = if (isPinned) Icons.Outlined.Check else Icons.Outlined.PushPin,
                                contentDescription = null,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(if (isPinned) "Pinned" else "Pin", fontSize = 11.sp)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun QuickChoiceRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    accent: Color,
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    val palette = ProfColors.current
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(palette.bgApp)
            .border(1.dp, palette.borderMain, RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 9.dp)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(32.dp)
                .background(accent.copy(alpha = 0.16f), CircleShape)
        ) {
            Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(17.dp))
        }
        Column(modifier = Modifier.weight(1f).padding(start = 10.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall, color = palette.textMain, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(subtitle, fontSize = 11.sp, color = palette.textMuted, maxLines = 1)
        }
    }
}
