package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.CallSplit
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.outlined.Quiz
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material3.AssistChip
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.LessonDoc
import com.example.data.ProfDoc
import com.example.data.SessionDoc
import com.example.ui.theme.ProfColors

/**
 * Sheet for switching sessions, creating a new chat, forking a quick aside,
 * and choosing which sessions appear in the floating system chat bubbles.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BubbleSessionPickerSheet(
    sessions: List<SessionDoc>,
    pinnedIds: List<String>,
    allProfs: List<ProfDoc>,
    dueLesson: LessonDoc?,
    onDismiss: () -> Unit,
    onCreateNew: (String?) -> Unit,
    onTogglePin: (String) -> Unit,
    onOpenSession: (String) -> Unit,
    onDeleteSession: (String) -> Unit = {},
    onForkAside: () -> Unit,
    onPinRecentTop3: () -> Unit,
    onReviewDueLesson: (LessonDoc) -> Unit
) {
    val palette = ProfColors.current
    val accent = MaterialTheme.colorScheme.primary
    val activeSessions = sessions.filter { s ->
        !s.archived && !(s.title.isBlank() || s.title == "New session")
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = palette.bgCard
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Sessions & Floating Bubbles",
                        style = MaterialTheme.typography.titleMedium,
                        color = palette.textMain
                    )
                    Text(
                        text = "Switch threads or pin sessions to your floating bubbles.",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textMuted
                    )
                }
                IconButton(onClick = onDismiss) {
                    Icon(
                        imageVector = Icons.Outlined.Close,
                        contentDescription = "Close session picker",
                        tint = palette.textMuted
                    )
                }
            }

            // Quick actions
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                AssistChip(
                    onClick = {
                        onCreateNew(null)
                        onDismiss()
                    },
                    label = { Text("New chat", fontSize = 12.sp) },
                    leadingIcon = {
                        Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    },
                    modifier = Modifier.testTag("picker_new_chat_chip")
                )
                AssistChip(
                    onClick = {
                        onForkAside()
                        onDismiss()
                    },
                    label = { Text("Quick aside", fontSize = 12.sp) },
                    leadingIcon = {
                        Icon(Icons.Outlined.CallSplit, contentDescription = null, modifier = Modifier.size(16.dp))
                    },
                    modifier = Modifier.testTag("picker_fork_aside_chip")
                )
                AssistChip(
                    onClick = {
                        onPinRecentTop3()
                        onDismiss()
                    },
                    label = { Text("Pin recent 3", fontSize = 12.sp) },
                    leadingIcon = {
                        Icon(Icons.Outlined.History, contentDescription = null, modifier = Modifier.size(16.dp))
                    },
                    modifier = Modifier.testTag("picker_pin_recent_chip")
                )
                if (dueLesson != null) {
                    AssistChip(
                        onClick = {
                            onReviewDueLesson(dueLesson)
                            onDismiss()
                        },
                        label = { Text("Review due", fontSize = 12.sp) },
                        leadingIcon = {
                            Icon(Icons.Outlined.Quiz, contentDescription = null, modifier = Modifier.size(16.dp))
                        },
                        modifier = Modifier.testTag("picker_review_due_chip")
                    )
                }
            }

            // Start directly with a specific Prof
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "New with:",
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.textMuted
                )
                allProfs.forEach { prof ->
                    Surface(
                        color = palette.bgSidebar,
                        shape = RoundedCornerShape(999.dp),
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .border(1.dp, palette.borderMain, RoundedCornerShape(999.dp))
                            .clickable {
                                onCreateNew(prof.id)
                                onDismiss()
                            }
                            .testTag("picker_new_prof_${prof.id}")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        ) {
                            PersonaAvatar(prof = prof, size = 18.dp, showRing = false)
                            Text(
                                text = prof.name,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium,
                                color = palette.textMain
                            )
                        }
                    }
                }
            }

            HorizontalDivider(color = palette.borderMain)

            // Pinned & Recent sessions list
            if (activeSessions.isEmpty()) {
                Text(
                    text = "No active sessions yet. Start a new chat above.",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textMuted,
                    modifier = Modifier.padding(vertical = 18.dp)
                )
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 360.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(activeSessions, key = { it.id }) { session ->
                        val prof = allProfs.firstOrNull { it.id.equals(session.profId, ignoreCase = true) }
                            ?: allProfs.firstOrNull()
                        val isPinned = session.id in pinnedIds
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (isPinned) accent.copy(alpha = 0.08f) else palette.bgSidebar)
                                .border(
                                    width = 1.dp,
                                    color = if (isPinned) accent.copy(alpha = 0.35f) else palette.borderMain,
                                    shape = RoundedCornerShape(12.dp)
                                )
                                .clickable {
                                    onOpenSession(session.id)
                                    onDismiss()
                                }
                                .padding(start = 12.dp, end = 4.dp, top = 6.dp, bottom = 6.dp)
                                .testTag("picker_session_${session.id}"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            PersonaAvatar(prof = prof, size = 28.dp, showRing = true)
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = session.title.ifBlank { "New session" },
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = palette.textMain,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = buildString {
                                        append(prof?.name ?: "Prof")
                                        if (isPinned) append(" · In bubbles")
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (isPinned) accent else palette.textMuted
                                )
                            }
                            IconButton(
                                onClick = { onTogglePin(session.id) },
                                modifier = Modifier.testTag("picker_pin_toggle_${session.id}")
                            ) {
                                Icon(
                                    imageVector = if (isPinned) Icons.Rounded.PushPin else Icons.Outlined.PushPin,
                                    contentDescription = if (isPinned) "Remove from bubbles" else "Add to bubbles",
                                    tint = if (isPinned) accent else palette.textMuted,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            IconButton(
                                onClick = { onDeleteSession(session.id) },
                                modifier = Modifier.testTag("picker_delete_session_${session.id}")
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Delete,
                                    contentDescription = "Delete ${session.title}",
                                    tint = MaterialTheme.colorScheme.error.copy(alpha = 0.85f),
                                    modifier = Modifier.size(17.dp)
                                )
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(16.dp))
        }
    }
}
