package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.DefaultProfs
import com.example.data.GeminiTutorEngine
import com.example.data.ProfDoc
import com.example.data.ProfDraft
import com.example.data.ProfDraftParser
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.ProfColors
import com.example.ui.theme.StatusAgain
import com.example.ui.theme.contrastOnAccent
import com.example.ui.theme.parseProfAccent
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

private data class ArchitectMessage(
    val id: String,
    val role: String, // "user" or "assistant"
    val rawContent: String,
    val displayText: String,
    val draft: ProfDraft? = null,
    val error: String? = null
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfArchitectSheet(
    targetProf: ProfDoc?,
    onDismiss: () -> Unit,
    onSwitchToManualForm: () -> Unit,
    onApplyDraft: (ProfDraft) -> Unit
) {
    val palette = ProfColors.current
    val accent = MaterialTheme.colorScheme.primary
    val onAccent = contrastOnAccent(accent)
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    val engine = remember { GeminiTutorEngine() }

    val isBuiltinOverride = remember(targetProf) {
        targetProf != null && DefaultProfs.builtin.any { it.id.equals(targetProf.id, ignoreCase = true) }
    }

    val openingText = remember(targetProf) {
        if (targetProf != null) {
            buildString {
                append("Let's tweak **${targetProf.name}** (${targetProf.title})!")
                if (isBuiltinOverride) {
                    append("\n\n*Saving will create your own customized version of ${targetProf.name}.*")
                }
                append("\n\nRight now, ${targetProf.name} focuses on: *${targetProf.description}*")
                append("\n\n**What would you like to change or add?** For example:")
                append("\n- Personality & tone (more witty, stricter, gentler, concise?)")
                append("\n- Extra teaching formats (quizzes, Mermaid diagrams, analogies, code labs?)")
                append("\n- Topics, frameworks, or routing keywords to add")
                append("\n- Guardrails (e.g., \"give hints before answers\")")
            }
        } else {
            buildString {
                append("Let's design a custom **Prof** together! I'll ask a few quick questions first so we nail their vibe before creating them.")
                append("\n\n**Tell me about the Prof you want:**")
                append("\n- What **subject & level** should they teach? (e.g., Organic Chemistry, Chess tactics, Spanish conversation)")
                append("\n- What **personality/voice** feels right? (calm mentor, Socratic coach, playful nerd, strict editor)")
                append("\n- Any **extras you want**? (diagrams, step-by-step drills, real-world analogies, guardrails, favorite color)")
            }
        }
    }

    val messages = remember(targetProf?.id) {
        mutableStateListOf(
            ArchitectMessage(
                id = "welcome",
                role = "assistant",
                rawContent = openingText,
                displayText = openingText
            )
        )
    }

    var inputText by remember { mutableStateOf("") }
    var isStreaming by remember { mutableStateOf(false) }
    var activeJob by remember { mutableStateOf<Job?>(null) }
    val listState = rememberLazyListState()

    val hasDraft = messages.any { it.draft != null }

    LaunchedEffect(messages.size, messages.lastOrNull()?.displayText?.length) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.lastIndex)
        }
    }

    fun sendUserText(raw: String) {
        val text = raw.trim()
        if (text.isEmpty() || isStreaming) return
        inputText = ""

        val historyPairs = messages
            .filter { it.error == null && it.rawContent.isNotBlank() }
            .map { it.role to it.rawContent }

        val userId = "u_${System.currentTimeMillis()}"
        val botId = "a_${System.currentTimeMillis() + 1}"
        messages.add(ArchitectMessage(id = userId, role = "user", rawContent = text, displayText = text))
        messages.add(ArchitectMessage(id = botId, role = "assistant", rawContent = "", displayText = ""))
        isStreaming = true

        activeJob?.cancel()
        activeJob = scope.launch {
            try {
                val full = engine.streamProfArchitectReply(
                    historyMessages = historyPairs,
                    currentProfContext = targetProf,
                    userPrompt = text,
                    onChunk = { accumulated ->
                        val sanitized = ProfDraftParser.sanitizeDisplay(accumulated, streaming = true)
                        val idx = messages.indexOfFirst { it.id == botId }
                        if (idx >= 0) {
                            messages[idx] = messages[idx].copy(
                                rawContent = accumulated,
                                displayText = sanitized
                            )
                        }
                    }
                )
                val sanitized = ProfDraftParser.sanitizeDisplay(full, streaming = false)
                val draft = ProfDraftParser.extractDraft(full)
                val idx = messages.indexOfFirst { it.id == botId }
                if (idx >= 0) {
                    messages[idx] = messages[idx].copy(
                        rawContent = full,
                        displayText = sanitized,
                        draft = draft
                    )
                }
            } catch (e: CancellationException) {
                val idx = messages.indexOfFirst { it.id == botId }
                if (idx >= 0 && messages[idx].displayText.isBlank()) {
                    messages[idx] = messages[idx].copy(displayText = "Stopped.")
                }
                throw e
            } catch (e: Exception) {
                val idx = messages.indexOfFirst { it.id == botId }
                if (idx >= 0) {
                    messages[idx] = messages[idx].copy(
                        error = e.localizedMessage ?: "Couldn't reach Prof Designer right now."
                    )
                }
            } finally {
                isStreaming = false
                activeJob = null
            }
        }
    }

    ModalBottomSheet(
        onDismissRequest = {
            activeJob?.cancel()
            onDismiss()
        },
        sheetState = sheetState,
        containerColor = palette.bgApp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.88f)
                .imePadding()
        ) {
            // Header
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .background(palette.bgSidebar)
                    .padding(start = 16.dp, end = 4.dp, top = 6.dp, bottom = 10.dp)
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(accent.copy(alpha = 0.16f))
                ) {
                    Icon(
                        Icons.Outlined.AutoAwesome,
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(18.dp)
                    )
                }
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (targetProf != null) "Tweak ${targetProf.name}" else "Design a Prof",
                        style = MaterialTheme.typography.titleMedium,
                        color = palette.textMain
                    )
                    Text(
                        text = if (targetProf != null) "Chat to customize & refine" else "Guided AI persona builder",
                        fontSize = 11.sp,
                        color = palette.textMuted
                    )
                }
                TextButton(
                    onClick = {
                        activeJob?.cancel()
                        onSwitchToManualForm()
                    },
                    modifier = Modifier.testTag("switch_manual_prof_form")
                ) {
                    Icon(Icons.Outlined.EditNote, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Form", fontSize = 12.sp)
                }
                IconButton(
                    onClick = {
                        activeJob?.cancel()
                        onDismiss()
                    }
                ) {
                    Icon(Icons.Outlined.Close, contentDescription = "Close designer", tint = palette.textMuted)
                }
            }
            HorizontalDivider(color = palette.borderMain)

            // Chat list
            LazyColumn(
                state = listState,
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                items(messages, key = { it.id }) { msg ->
                    if (msg.role == "user") {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End
                        ) {
                            Surface(
                                color = accent.copy(alpha = 0.16f),
                                shape = RoundedCornerShape(16.dp, 4.dp, 16.dp, 16.dp),
                                modifier = Modifier
                                    .widthIn(max = 300.dp)
                                    .border(1.dp, accent.copy(alpha = 0.35f), RoundedCornerShape(16.dp, 4.dp, 16.dp, 16.dp))
                            ) {
                                Text(
                                    text = msg.displayText,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = palette.textMain,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp)
                                )
                            }
                        }
                    } else {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(4.dp, 16.dp, 16.dp, 16.dp))
                                    .background(palette.bgCard)
                                    .border(1.dp, palette.borderMain, RoundedCornerShape(4.dp, 16.dp, 16.dp, 16.dp))
                                    .padding(12.dp)
                            ) {
                                when {
                                    msg.error != null -> {
                                        Text(msg.error, color = StatusAgain, style = MaterialTheme.typography.bodySmall)
                                    }
                                    msg.displayText.isBlank() && isStreaming -> {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            CircularProgressIndicator(
                                                modifier = Modifier.size(14.dp),
                                                strokeWidth = 1.6.dp,
                                                color = accent
                                            )
                                            Text("Thinking…", style = MaterialTheme.typography.bodySmall, color = palette.textMuted)
                                        }
                                    }
                                    else -> {
                                        ProfMarkdownView(
                                            markdown = msg.displayText,
                                            fontScale = 0.96f,
                                            accent = accent
                                        )
                                    }
                                }
                            }

                            msg.draft?.let { draft ->
                                ProfDraftCard(
                                    draft = draft,
                                    isUpdate = targetProf != null,
                                    onApply = {
                                        val finalDraft = if (targetProf != null && draft.id.isBlank()) {
                                            draft.copy(id = targetProf.id)
                                        } else {
                                            draft
                                        }
                                        onApplyDraft(finalDraft)
                                        onDismiss()
                                    },
                                    onRefine = {
                                        inputText = "Tweak this draft: "
                                    }
                                )
                            }
                        }
                    }
                }
            }

            // Dynamic suggestion chips
            HorizontalDivider(color = palette.borderMain)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(palette.bgSidebar)
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                val quickPrompts = remember(targetProf?.id, hasDraft, messages.size) {
                    when {
                        hasDraft -> listOf(
                            "Make them stricter",
                            "Add more analogies",
                            "Shorten replies",
                            "Change color"
                        )
                        targetProf != null -> listOf(
                            "Make replies tighter",
                            "Add tougher quizzes",
                            "Use more diagrams",
                            "Ready — generate update!"
                        )
                        messages.size <= 2 -> listOf(
                            "Math & proofs tutor",
                            "Strict Socratic coach",
                            "Language partner",
                            "Exam prep mentor"
                        )
                        else -> listOf(
                            "Add step-by-step drills",
                            "Hints before answers",
                            "Suggest a vibe & color",
                            "Looks great — create draft!"
                        )
                    }
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                ) {
                    quickPrompts.forEach { label ->
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .background(palette.bgCard)
                                .border(1.dp, palette.borderMain, RoundedCornerShape(999.dp))
                                .clickable(enabled = !isStreaming) { sendUserText(label) }
                                .padding(horizontal = 11.dp, vertical = 6.dp)
                        ) {
                            Text(label, fontSize = 11.sp, color = accent, fontWeight = FontWeight.Medium)
                        }
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    OutlinedTextField(
                        value = inputText,
                        onValueChange = { inputText = it },
                        placeholder = {
                            Text(
                                text = if (targetProf != null) "Describe what to tweak…" else "Describe your ideal Prof…",
                                fontSize = 13.sp
                            )
                        },
                        maxLines = 4,
                        shape = RoundedCornerShape(14.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = palette.bgApp,
                            unfocusedContainerColor = palette.bgApp,
                            focusedBorderColor = accent,
                            unfocusedBorderColor = palette.borderMain
                        ),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                        keyboardActions = KeyboardActions(onSend = { sendUserText(inputText) }),
                        modifier = Modifier.weight(1f).testTag("prof_architect_input")
                    )

                    if (isStreaming) {
                        IconButton(
                            onClick = { activeJob?.cancel() },
                            colors = IconButtonDefaults.iconButtonColors(
                                containerColor = StatusAgain,
                                contentColor = Color.White
                            ),
                            modifier = Modifier.size(48.dp)
                        ) {
                            Icon(Icons.Rounded.Stop, contentDescription = "Stop", modifier = Modifier.size(20.dp))
                        }
                    } else {
                        IconButton(
                            enabled = inputText.isNotBlank(),
                            onClick = { sendUserText(inputText) },
                            colors = IconButtonDefaults.iconButtonColors(
                                containerColor = accent,
                                contentColor = onAccent,
                                disabledContainerColor = palette.bgMuted,
                                disabledContentColor = palette.textMuted
                            ),
                            modifier = Modifier.size(48.dp).testTag("prof_architect_send")
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = "Send", modifier = Modifier.size(20.dp))
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ProfDraftCard(
    draft: ProfDraft,
    isUpdate: Boolean,
    onApply: () -> Unit,
    onRefine: () -> Unit
) {
    val palette = ProfColors.current
    val draftAccent = parseProfAccent(draft.accent)
    var showPrompt by remember { mutableStateOf(false) }

    Column(
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(draftAccent.copy(alpha = 0.08f))
            .border(1.5.dp, draftAccent.copy(alpha = 0.55f), RoundedCornerShape(16.dp))
            .padding(14.dp)
            .testTag("prof_draft_preview_card")
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(draftAccent)
            ) {
                Text(
                    text = draft.name.take(2).uppercase(),
                    color = contrastOnAccent(draftAccent),
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = draft.name,
                    style = MaterialTheme.typography.titleMedium,
                    color = draftAccent,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = draft.title,
                    style = MaterialTheme.typography.labelMedium,
                    color = palette.textMain,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Text(
                text = draft.accent.uppercase(),
                fontFamily = JetBrainsMonoFontFamily,
                fontSize = 10.sp,
                color = palette.textMuted
            )
        }

        if (draft.description.isNotBlank()) {
            Text(draft.description, style = MaterialTheme.typography.bodySmall, color = palette.textMain)
        }

        if (draft.keywords.isNotEmpty()) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                draft.keywords.take(8).forEach { kw ->
                    Surface(
                        color = palette.bgCard,
                        shape = RoundedCornerShape(999.dp),
                        modifier = Modifier.border(0.5.dp, palette.borderMain, RoundedCornerShape(999.dp))
                    ) {
                        Text(
                            text = kw,
                            fontSize = 10.sp,
                            color = palette.textMuted,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }
            }
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .clip(RoundedCornerShape(8.dp))
                .clickable { showPrompt = !showPrompt }
                .padding(vertical = 2.dp)
        ) {
            Icon(
                imageVector = if (showPrompt) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                contentDescription = null,
                tint = draftAccent,
                modifier = Modifier.size(16.dp)
            )
            Spacer(Modifier.width(4.dp))
            Text(
                text = if (showPrompt) "Hide teaching instructions" else "Preview teaching instructions",
                fontSize = 11.sp,
                color = draftAccent,
                fontWeight = FontWeight.Medium
            )
        }

        AnimatedVisibility(visible = showPrompt) {
            Surface(
                color = palette.bgCard,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = draft.systemHint,
                    style = MaterialTheme.typography.bodySmall,
                    fontSize = 11.sp,
                    color = palette.textMuted,
                    modifier = Modifier.padding(10.dp)
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedButton(
                onClick = onRefine,
                modifier = Modifier.weight(1f)
            ) {
                Text("Keep tweaking", fontSize = 12.sp)
            }
            Button(
                onClick = onApply,
                colors = ButtonDefaults.buttonColors(
                    containerColor = draftAccent,
                    contentColor = contrastOnAccent(draftAccent)
                ),
                modifier = Modifier.weight(1f).testTag("apply_prof_draft_button")
            ) {
                Icon(Icons.Outlined.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(5.dp))
                Text(if (isUpdate) "Save changes" else "Create Prof", fontSize = 12.sp)
            }
        }
    }
}
