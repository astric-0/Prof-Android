package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Archive
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.AutoStories
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Forum
import androidx.compose.material.icons.outlined.MenuBook
import androidx.compose.material.icons.outlined.PersonAdd
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Quiz
import androidx.compose.material.icons.outlined.School
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Unarchive
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.LessonDoc
import com.example.data.ProfDoc
import com.example.data.ProtocolParser
import com.example.data.SessionDoc
import com.example.ui.theme.FrauncesFontFamily
import com.example.ui.theme.ProfColors
import com.example.ui.theme.WarningAmber
import com.example.ui.theme.parseProfAccent

@Composable
fun SidebarPane(
    sessions: List<SessionDoc>,
    lessons: List<LessonDoc>,
    allProfs: List<ProfDoc>,
    activeSessionId: String?,
    selectedLessonSlug: String?,
    onSelectSession: (String) -> Unit,
    onNewSession: (String?) -> Unit,
    onArchiveSession: (String, Boolean) -> Unit,
    onDeleteSession: (String) -> Unit,
    onSelectLesson: (LessonDoc) -> Unit,
    onReviewLesson: (LessonDoc) -> Unit,
    onResumeLesson: (LessonDoc) -> Unit,
    onOpenSettings: () -> Unit,
    onOpenAddProf: () -> Unit,
    onOpenProfDesigner: (ProfDoc?) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val palette = ProfColors.current
    var sectionIndex by remember { mutableIntStateOf(0) }
    var searchQuery by remember { mutableStateOf("") }
    var showArchived by remember { mutableStateOf(false) }
    var pendingDeleteSession by remember { mutableStateOf<SessionDoc?>(null) }
    val today = remember { ProtocolParser.todayIso() }
    val dueCount = remember(lessons, today) { lessons.count { it.isDueOn(today) } }

    pendingDeleteSession?.let { target ->
        AlertDialog(
            onDismissRequest = { pendingDeleteSession = null },
            containerColor = palette.bgCard,
            title = { Text("Delete chat?", color = palette.textMain) },
            text = {
                Text(
                    text = "\"${target.title.ifBlank { "Untitled session" }}\" and all its messages will be permanently deleted.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.textMuted
                )
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteSession = null }) {
                    Text("Cancel")
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteSession(target.id)
                        pendingDeleteSession = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier.testTag("confirm_delete_session_button")
                ) {
                    Text("Delete")
                }
            }
        )
    }

    Column(
        modifier = modifier
            .fillMaxHeight()
            .background(palette.bgSidebar)
            .statusBarsPadding()
    ) {
        // Brand Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 6.dp, top = 12.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Prof",
                    fontFamily = FrauncesFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 24.sp,
                    color = palette.textMain
                )
                if (dueCount > 0) {
                    Surface(
                        color = WarningAmber.copy(alpha = 0.18f),
                        shape = RoundedCornerShape(999.dp)
                    ) {
                        Text(
                            text = "$dueCount due",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = WarningAmber,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }
            }
            Row {
                IconButton(
                    onClick = { onNewSession(null) },
                    modifier = Modifier.testTag("new_session_button")
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = "New session", tint = palette.textMain)
                }
                IconButton(
                    onClick = onOpenSettings,
                    modifier = Modifier.testTag("settings_button")
                ) {
                    Icon(Icons.Outlined.Settings, contentDescription = "Settings", tint = palette.textMuted)
                }
            }
        }

        // Section Tabs
        TabRow(
            selectedTabIndex = sectionIndex,
            containerColor = palette.bgSidebar,
            contentColor = MaterialTheme.colorScheme.primary
        ) {
            Tab(
                selected = sectionIndex == 0,
                onClick = { sectionIndex = 0 },
                text = { Text("Chats", fontSize = 12.sp) },
                icon = { Icon(Icons.Outlined.Forum, contentDescription = null, modifier = Modifier.size(16.dp)) },
                modifier = Modifier.testTag("sidebar_tab_chats")
            )
            Tab(
                selected = sectionIndex == 1,
                onClick = { sectionIndex = 1 },
                text = { Text("Lessons", fontSize = 12.sp) },
                icon = { Icon(Icons.Outlined.MenuBook, contentDescription = null, modifier = Modifier.size(16.dp)) },
                modifier = Modifier.testTag("sidebar_tab_lessons")
            )
            Tab(
                selected = sectionIndex == 2,
                onClick = { sectionIndex = 2 },
                text = { Text("Profs", fontSize = 12.sp) },
                icon = { Icon(Icons.Outlined.School, contentDescription = null, modifier = Modifier.size(16.dp)) },
                modifier = Modifier.testTag("sidebar_tab_profs")
            )
        }

        HorizontalDivider(color = palette.borderMain)

        when (sectionIndex) {
            0 -> {
                Column(modifier = Modifier.weight(1f)) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = { Text("Search sessions…", fontSize = 12.sp, color = palette.textMuted) },
                        leadingIcon = {
                            Icon(Icons.Outlined.Search, contentDescription = null, modifier = Modifier.size(16.dp))
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(10.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = palette.bgCard,
                            unfocusedContainerColor = palette.bgCard,
                            unfocusedBorderColor = palette.borderMain
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(10.dp)
                    )

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (showArchived) "Archived" else "Active threads",
                            style = MaterialTheme.typography.labelMedium,
                            color = palette.textMuted
                        )
                        TextButton(onClick = { showArchived = !showArchived }) {
                            Text(if (showArchived) "Show active" else "Archived", fontSize = 11.sp)
                        }
                    }

                    val filtered = remember(sessions, searchQuery, showArchived, activeSessionId) {
                        sessions.filter { it.archived == showArchived }
                            .filterNot { s ->
                                s.id != activeSessionId &&
                                    (s.title.isBlank() || s.title == "New session") &&
                                    s.seed.isNullOrBlank() &&
                                    s.lessonSlug.isNullOrBlank()
                            }
                            .filter {
                                searchQuery.isBlank() ||
                                    it.title.contains(searchQuery, ignoreCase = true) ||
                                    it.tags.any { t -> t.contains(searchQuery, ignoreCase = true) }
                            }
                    }

                    if (filtered.isEmpty()) {
                        EmptySidebarHint(
                            icon = Icons.Outlined.Forum,
                            message = if (showArchived) "No archived threads yet." else "Start a conversation with Dev, Phil, or Ric."
                        )
                    } else {
                        LazyColumn(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            items(filtered, key = { it.id }) { session ->
                                val prof = allProfs.firstOrNull { it.id.equals(session.profId, ignoreCase = true) }
                                val accent = parseProfAccent(prof?.accent)
                                val isSelected = session.id == activeSessionId
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 8.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(if (isSelected) accent.copy(alpha = 0.14f) else Color.Transparent)
                                        .border(
                                            width = if (isSelected) 1.dp else 0.dp,
                                            color = if (isSelected) accent.copy(alpha = 0.45f) else Color.Transparent,
                                            shape = RoundedCornerShape(10.dp)
                                        )
                                        .clickable { onSelectSession(session.id) }
                                        .padding(start = 10.dp, top = 6.dp, bottom = 6.dp, end = 2.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    PersonaAvatar(prof = prof, size = 28.dp)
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
                                            text = buildString {
                                                append(prof?.name ?: session.profId)
                                                if (!session.routeFrom.isNullOrBlank()) append(" · Fork")
                                                if (session.tags.isNotEmpty()) append(" · ${session.tags.first()}")
                                            },
                                            style = MaterialTheme.typography.bodySmall,
                                            fontSize = 11.sp,
                                            color = palette.textMuted,
                                            maxLines = 1
                                        )
                                    }
                                    IconButton(
                                        onClick = { onArchiveSession(session.id, !session.archived) }
                                    ) {
                                        Icon(
                                            imageVector = if (session.archived) Icons.Outlined.Unarchive else Icons.Outlined.Archive,
                                            contentDescription = if (session.archived) "Restore" else "Archive",
                                            tint = palette.textMuted,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                    IconButton(
                                        onClick = { pendingDeleteSession = session },
                                        modifier = Modifier.testTag("delete_session_${session.id}")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.Delete,
                                            contentDescription = "Delete session",
                                            tint = MaterialTheme.colorScheme.error.copy(alpha = 0.85f),
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            1 -> {
                if (lessons.isEmpty()) {
                    EmptySidebarHint(
                        icon = Icons.Outlined.AutoStories,
                        message = "Tap Save during any chat to build your spaced-repetition lesson library."
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .weight(1f)
                            .padding(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(lessons, key = { it.id }) { lesson ->
                            val isDue = lesson.isDueOn(today)
                            val prof = allProfs.firstOrNull { it.id.equals(lesson.profId, ignoreCase = true) }
                            val accent = parseProfAccent(prof?.accent)
                            val isSelected = lesson.id == selectedLessonSlug
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(if (isSelected) accent.copy(alpha = 0.12f) else palette.bgCard)
                                    .border(
                                        1.dp,
                                        if (isDue) WarningAmber.copy(alpha = 0.6f) else palette.borderMain,
                                        RoundedCornerShape(12.dp)
                                    )
                                    .clickable { onSelectLesson(lesson) }
                                    .padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = lesson.title,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = palette.textMain,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    if (isDue) {
                                        Surface(
                                            color = WarningAmber.copy(alpha = 0.18f),
                                            shape = RoundedCornerShape(999.dp)
                                        ) {
                                            Text(
                                                text = "Due",
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                color = WarningAmber,
                                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                            )
                                        }
                                    }
                                }
                                if (lesson.summary.isNotBlank()) {
                                    Text(
                                        text = lesson.summary,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = palette.textMuted,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Button(
                                        onClick = { onReviewLesson(lesson) },
                                        colors = ButtonDefaults.buttonColors(containerColor = accent),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(Icons.Outlined.Quiz, contentDescription = null, modifier = Modifier.size(14.dp))
                                        Spacer(Modifier.size(4.dp))
                                        Text("Review", fontSize = 11.sp)
                                    }
                                    TextButton(
                                        onClick = { onResumeLesson(lesson) },
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(Icons.Outlined.PlayArrow, contentDescription = null, modifier = Modifier.size(14.dp))
                                        Spacer(Modifier.size(2.dp))
                                        Text("Resume", fontSize = 11.sp)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            else -> {
                LazyColumn(
                    modifier = Modifier
                        .weight(1f)
                        .padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(allProfs, key = { it.id }) { prof ->
                        val accent = parseProfAccent(prof.accent)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(palette.bgCard)
                                .border(1.dp, palette.borderMain, RoundedCornerShape(14.dp))
                                .clickable { onNewSession(prof.id) }
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            PersonaAvatar(prof = prof, size = 44.dp, showRing = true)
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = prof.name,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = accent
                                )
                                Text(
                                    text = prof.title,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = palette.textMain
                                )
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    text = prof.description,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = palette.textMuted,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            IconButton(
                                onClick = { onOpenProfDesigner(prof) },
                                modifier = Modifier.testTag("tweak_prof_${prof.id}")
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Edit,
                                    contentDescription = "Tweak ${prof.name}",
                                    tint = palette.textMuted,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                    item {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 6.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Button(
                                onClick = { onOpenProfDesigner(null) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("design_prof_chat_button")
                            ) {
                                Icon(Icons.Outlined.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.size(6.dp))
                                Text("Design Prof with Chat")
                            }
                            TextButton(
                                onClick = onOpenAddProf,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("add_custom_prof_button")
                            ) {
                                Icon(Icons.Outlined.PersonAdd, contentDescription = null, modifier = Modifier.size(15.dp))
                                Spacer(Modifier.size(6.dp))
                                Text("Quick manual form", fontSize = 12.sp)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun EmptySidebarHint(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    message: String
) {
    val palette = ProfColors.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(48.dp)
                .background(palette.bgMuted, CircleShape)
        ) {
            Icon(icon, contentDescription = null, tint = palette.textMuted)
        }
        Text(
            text = message,
            style = MaterialTheme.typography.bodySmall,
            color = palette.textMuted
        )
    }
}
