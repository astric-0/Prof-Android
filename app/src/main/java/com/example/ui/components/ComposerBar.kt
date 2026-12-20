package com.example.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.outlined.AccountTree
import androidx.compose.material.icons.outlined.AutoFixHigh
import androidx.compose.material.icons.outlined.BookmarkAdd
import androidx.compose.material.icons.outlined.BugReport
import androidx.compose.material.icons.outlined.CallSplit
import androidx.compose.material.icons.outlined.CompareArrows
import androidx.compose.material.icons.outlined.ContentPaste
import androidx.compose.material.icons.outlined.FormatQuote
import androidx.compose.material.icons.outlined.Lightbulb
import androidx.compose.material.icons.outlined.Psychology
import androidx.compose.material.icons.outlined.Quiz
import androidx.compose.material.icons.outlined.Replay
import androidx.compose.material.icons.outlined.Science
import androidx.compose.material.icons.outlined.SelfImprovement
import androidx.compose.material.icons.outlined.ShortText
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.AskMode
import com.example.data.MessageDoc
import com.example.data.ProfDoc
import com.example.data.replyLengthPreset
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.ProfColors
import com.example.ui.theme.parseProfAccent
import kotlin.math.roundToInt

data class DynamicChip(
    val id: String,
    val label: String,
    val icon: ImageVector,
    val mode: AskMode? = null,
    val quickPrompt: String? = null,
    val isClip: Boolean = false
)

/**
 * Computes contextually relevant action chips based on active persona,
 * conversation stage (empty, quiz active, quiz finished, deep thread),
 * live typing keywords, and clipboard state.
 */
private fun buildDynamicChips(
    activeProf: ProfDoc?,
    messages: List<MessageDoc>,
    inputText: String,
    composerMode: AskMode,
    hasClipboard: Boolean
): List<DynamicChip> {
    val chips = mutableListOf<DynamicChip>()
    val profId = activeProf?.id?.lowercase() ?: "dev"
    val lowerInput = inputText.lowercase()
    val lastAssistant = messages.lastOrNull { it.role == "assistant" }
    val lastContent = lastAssistant?.content?.lowercase().orEmpty()

    val isQuizFinished = lastAssistant?.reviewScore != null && lastAssistant.reviewOf != null
    val isQuizInProgress = !isQuizFinished && (
        composerMode == AskMode.QUIZ ||
            composerMode == AskMode.REVIEW ||
            lastContent.contains("question 1") ||
            lastContent.contains("question 2") ||
            lastContent.contains("question 3")
        )

    // 1. Highest priority: live quiz state
    if (isQuizInProgress) {
        chips.add(DynamicChip("hint", "Hint", Icons.Outlined.Lightbulb, quickPrompt = "Give me a gentle hint for this question without revealing the answer."))
        chips.add(DynamicChip("skip_q", "Next Q", Icons.Outlined.Quiz, quickPrompt = "Reveal the answer concisely and ask the next question."))
        chips.add(DynamicChip("exit_quiz", "Exit Quiz", Icons.Outlined.Psychology, mode = AskMode.EXPLAIN))
    } else if (isQuizFinished) {
        chips.add(DynamicChip("save_after_quiz", "Save", Icons.Outlined.BookmarkAdd, mode = AskMode.SAVE))
        chips.add(DynamicChip("weak_spot", "Weak spot", Icons.Outlined.WarningAmber, quickPrompt = "Explain the weakest concept from that quiz with a crisp example."))
        chips.add(DynamicChip("retake", "Retake", Icons.Outlined.Replay, mode = AskMode.QUIZ, quickPrompt = "Give me a fresh 3-question quiz on the same topic, one question at a time."))
    }

    // 2. Typing-triggered dynamic suggestions
    if (lowerInput.contains("error") || lowerInput.contains("bug") || lowerInput.contains("crash") || lowerInput.contains("exception")) {
        chips.add(DynamicChip("debug", "Debug", Icons.Outlined.BugReport, mode = AskMode.EXPLAIN, quickPrompt = if (inputText.isNotBlank()) "Debug this step by step and show the root cause:\n$inputText" else null))
    }
    if (lowerInput.contains(" vs ") || lowerInput.contains("compare") || lowerInput.contains("difference")) {
        chips.add(DynamicChip("compare", "Compare", Icons.Outlined.CompareArrows, mode = AskMode.EXPLAIN, quickPrompt = if (inputText.isNotBlank()) "Compare with a compact table and trade-offs:\n$inputText" else null))
    }

    // 3. Persona-specific contextual chips
    when (profId) {
        "phil" -> {
            if (messages.isNotEmpty()) {
                chips.add(DynamicChip("thought_exp", "Thought Exp.", Icons.Outlined.Psychology, quickPrompt = "Give me a vivid thought experiment that tests this ethical principle."))
                chips.add(DynamicChip("socratic", "Challenge me", Icons.Outlined.CompareArrows, quickPrompt = "Challenge my understanding with a sharp Socratic counter-argument."))
            } else {
                chips.add(DynamicChip("trolley", "Dilemma", Icons.Outlined.Psychology, quickPrompt = "Give me a classic moral dilemma and walk through Kant, Mill, and Aristotle."))
            }
        }
        "ric" -> {
            chips.add(DynamicChip("reflect", "Reflect", Icons.Outlined.SelfImprovement, mode = AskMode.REFLECT))
            chips.add(DynamicChip("line_by_line", "Line-by-line", Icons.Outlined.FormatQuote, quickPrompt = "Unpack this stanza line by line—literal surface, metaphor, and subtext."))
            if (messages.isNotEmpty()) {
                chips.add(DynamicChip("volta", "Find volta", Icons.Outlined.AutoFixHigh, quickPrompt = "Where is the emotional turn (volta) and what shifts in the imagery?"))
            }
        }
        else -> {
            if (messages.isNotEmpty()) {
                chips.add(DynamicChip("diagram", "Diagram", Icons.Outlined.AccountTree, quickPrompt = "Draw a compact Mermaid diagram showing how this works."))
                chips.add(DynamicChip("gotchas", "Gotchas", Icons.Outlined.WarningAmber, quickPrompt = "Give me a Gotchas table: trap | why | fix for what we just discussed."))
                chips.add(DynamicChip("lab", "Try Lab", Icons.Outlined.Science, quickPrompt = "Give me a safe 5-minute hands-on lab to see this with my own eyes."))
            } else {
                chips.add(DynamicChip("eli5", "ELI5", Icons.Outlined.Lightbulb, mode = AskMode.EXPLAIN, quickPrompt = if (inputText.isNotBlank()) "Explain this simply with an intuitive analogy first:\n$inputText" else null))
            }
        }
    }

    // 4. Core session actions ordered by relevance
    if (messages.size >= 4 && !isQuizInProgress) {
        chips.add(DynamicChip("tldr", "TL;DR", Icons.Outlined.ShortText, quickPrompt = "Summarize everything we covered so far in 4 crisp bullets."))
    }
    if (!isQuizInProgress && !isQuizFinished && messages.isNotEmpty()) {
        chips.add(DynamicChip("quiz", "Quiz", Icons.Outlined.Quiz, mode = AskMode.QUIZ))
    }
    chips.add(DynamicChip("aside", "Aside", Icons.Outlined.CallSplit, mode = AskMode.ASIDE))
    if (messages.isNotEmpty() && !isQuizFinished) {
        chips.add(DynamicChip("save", "Save", Icons.Outlined.BookmarkAdd, mode = AskMode.SAVE))
    }
    if (hasClipboard || messages.isEmpty()) {
        chips.add(DynamicChip("clip", "Clip", Icons.Outlined.ContentPaste, isClip = true))
    }

    return chips.distinctBy { it.id }.take(7)
}

@Composable
fun ComposerBar(
    inputText: String,
    onInputChange: (String) -> Unit,
    composerMode: AskMode,
    onModeSelected: (AskMode) -> Unit,
    activeProf: ProfDoc?,
    allProfs: List<ProfDoc>,
    messages: List<MessageDoc>,
    replyLength: Int,
    onReplyLengthChange: (Int) -> Unit,
    isStreaming: Boolean,
    onSelectProf: (String) -> Unit,
    onSend: (String, AskMode) -> Unit,
    onStop: () -> Unit,
    onClipExplain: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = ProfColors.current
    val accent = MaterialTheme.colorScheme.primary
    val clipboard = LocalClipboardManager.current
    var showProfMenu by remember { mutableStateOf(false) }
    var showLengthSlider by remember { mutableStateOf(false) }
    val hasClipboard = clipboard.hasText()
    val lengthPreset = replyLengthPreset(replyLength)

    val dynamicChips = remember(activeProf?.id, messages.size, messages.lastOrNull()?.id, messages.lastOrNull()?.reviewScore, inputText, composerMode, hasClipboard) {
        buildDynamicChips(
            activeProf = activeProf,
            messages = messages,
            inputText = inputText,
            composerMode = composerMode,
            hasClipboard = hasClipboard
        )
    }

    val placeholder = when (composerMode) {
        AskMode.EXPLAIN -> "Ask ${activeProf?.name ?: "Prof"} anything…"
        AskMode.ASIDE -> "Quick tangent — spins into its own bubble…"
        AskMode.QUIZ -> "Answer question or tap Send to start quiz…"
        AskMode.REFLECT -> "Share a line or thought to mirror gently…"
        AskMode.SAVE -> "Optional title/focus, or tap Send to save…"
        AskMode.REVIEW -> "Answer the current review question…"
    }

    Surface(
        color = palette.bgApp,
        tonalElevation = 2.dp,
        modifier = modifier
            .fillMaxWidth()
            .border(width = 0.5.dp, color = palette.borderMain)
            .navigationBarsPadding()
            .imePadding()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            // Inline collapsible Reply Length slider
            AnimatedVisibility(visible = showLengthSlider) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(palette.bgCard, RoundedCornerShape(12.dp))
                        .border(1.dp, palette.borderMain, RoundedCornerShape(12.dp))
                        .padding(horizontal = 12.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = "Reply depth · ${lengthPreset.level}/5 ${lengthPreset.label}",
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 11.sp,
                        color = accent
                    )
                    Slider(
                        value = replyLength.toFloat(),
                        onValueChange = { onReplyLengthChange(it.roundToInt().coerceIn(1, 5)) },
                        valueRange = 1f..5f,
                        steps = 3,
                        colors = SliderDefaults.colors(thumbColor = accent, activeTrackColor = accent),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("reply_length_slider")
                    )
                }
            }

            // Dynamic context-aware chip strip above keyboard
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box {
                    FilterChip(
                        selected = true,
                        onClick = { showProfMenu = true },
                        label = { Text(activeProf?.name ?: "Prof", fontSize = 11.5.sp) },
                        leadingIcon = { PersonaAvatar(prof = activeProf, size = 18.dp) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = accent.copy(alpha = 0.16f),
                            selectedLabelColor = accent
                        ),
                        modifier = Modifier.testTag("composer_prof_picker")
                    )
                    DropdownMenu(
                        expanded = showProfMenu,
                        onDismissRequest = { showProfMenu = false }
                    ) {
                        allProfs.forEach { prof ->
                            DropdownMenuItem(
                                text = {
                                    Column {
                                        Text(prof.name, style = MaterialTheme.typography.titleSmall)
                                        Text(prof.title, style = MaterialTheme.typography.bodySmall, color = palette.textMuted)
                                    }
                                },
                                leadingIcon = { PersonaAvatar(prof = prof, size = 24.dp) },
                                onClick = {
                                    showProfMenu = false
                                    onSelectProf(prof.id)
                                }
                            )
                        }
                    }
                }

                // Compact Reply Length toggle chip
                FilterChip(
                    selected = showLengthSlider,
                    onClick = { showLengthSlider = !showLengthSlider },
                    label = { Text("${lengthPreset.level}/5 ${lengthPreset.label}", fontSize = 11.sp) },
                    leadingIcon = { Icon(Icons.Outlined.Tune, contentDescription = "Reply depth", modifier = Modifier.size(14.dp)) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = accent.copy(alpha = 0.16f),
                        selectedLabelColor = accent,
                        selectedLeadingIconColor = accent
                    ),
                    modifier = Modifier.testTag("length_chip_toggle")
                )

                // Contextual dynamic chips
                dynamicChips.forEach { chip ->
                    val isSelected = chip.mode != null && chip.mode == composerMode && chip.quickPrompt == null
                    FilterChip(
                        selected = isSelected,
                        onClick = {
                            when {
                                chip.isClip -> {
                                    val clipped = clipboard.getText()?.text?.trim().orEmpty()
                                    onClipExplain(clipped)
                                }
                                chip.quickPrompt != null && !isStreaming -> {
                                    onSend(chip.quickPrompt, chip.mode ?: AskMode.EXPLAIN)
                                }
                                chip.mode == AskMode.QUIZ && inputText.isBlank() && !isStreaming -> {
                                    onModeSelected(AskMode.QUIZ)
                                    onSend("", AskMode.QUIZ)
                                }
                                chip.mode == AskMode.SAVE && !isStreaming -> {
                                    onSend(inputText, AskMode.SAVE)
                                }
                                chip.mode != null -> {
                                    onModeSelected(chip.mode)
                                }
                            }
                        },
                        label = { Text(chip.label, fontSize = 11.5.sp) },
                        leadingIcon = { Icon(chip.icon, contentDescription = null, modifier = Modifier.size(14.dp)) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = accent.copy(alpha = 0.16f),
                            selectedLabelColor = accent,
                            selectedLeadingIconColor = accent
                        ),
                        modifier = Modifier.testTag("dynamic_chip_${chip.id}")
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = inputText,
                    onValueChange = onInputChange,
                    placeholder = {
                        Text(
                            text = placeholder,
                            color = palette.textMuted,
                            fontSize = 14.sp,
                            maxLines = 1
                        )
                    },
                    maxLines = 5,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                    keyboardActions = KeyboardActions(
                        onSend = {
                            if (!isStreaming) onSend(inputText, composerMode)
                        }
                    ),
                    shape = RoundedCornerShape(16.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = palette.bgCard,
                        unfocusedContainerColor = palette.bgCard,
                        focusedBorderColor = accent,
                        unfocusedBorderColor = palette.borderMain,
                        focusedTextColor = palette.textMain,
                        unfocusedTextColor = palette.textMain
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("prompt_input")
                )

                val canSend = inputText.isNotBlank() || composerMode == AskMode.QUIZ || composerMode == AskMode.SAVE
                IconButton(
                    onClick = {
                        if (isStreaming) onStop()
                        else if (canSend) onSend(inputText, composerMode)
                    },
                    enabled = isStreaming || canSend,
                    colors = IconButtonDefaults.filledIconButtonColors(
                        containerColor = if (isStreaming) MaterialTheme.colorScheme.error else accent,
                        contentColor = Color.White,
                        disabledContainerColor = palette.bgMuted,
                        disabledContentColor = palette.textMuted
                    ),
                    modifier = Modifier
                        .size(48.dp)
                        .background(
                            color = when {
                                isStreaming -> MaterialTheme.colorScheme.error
                                canSend -> accent
                                else -> palette.bgMuted
                            },
                            shape = CircleShape
                        )
                        .testTag(if (isStreaming) "stop_button" else "send_button")
                ) {
                    AnimatedContent(
                        targetState = isStreaming,
                        transitionSpec = {
                            (scaleIn(initialScale = 0.65f, animationSpec = tween(160)) + fadeIn(tween(150))) togetherWith
                                (scaleOut(targetScale = 0.65f, animationSpec = tween(120)) + fadeOut(tween(120)))
                        },
                        label = "send_stop_swap"
                    ) { streaming ->
                        Icon(
                            imageVector = if (streaming) Icons.Rounded.Stop else Icons.AutoMirrored.Rounded.Send,
                            contentDescription = if (streaming) "Stop generation" else "Send message",
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }
    }
}
