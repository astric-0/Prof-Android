package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountTree
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.ReviewQuality
import com.example.ui.theme.CodeBlockBg
import com.example.ui.theme.CodeBlockText
import com.example.ui.theme.FrauncesFontFamily
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.ProfColors
import com.example.ui.theme.StatusAgain
import com.example.ui.theme.StatusEasy
import com.example.ui.theme.StatusGood
import com.example.ui.theme.WarningAmber

private sealed interface MdBlock {
    data class Heading(val level: Int, val text: String) : MdBlock
    data class Paragraph(val text: String) : MdBlock
    data class Bullet(val marker: String, val text: String) : MdBlock
    data class Quote(val text: String) : MdBlock
    data class CodeBlock(val language: String, val code: String) : MdBlock
    data class Table(val headers: List<String>, val rows: List<List<String>>) : MdBlock
    data object Divider : MdBlock
}

private fun parseMarkdownBlocks(raw: String): List<MdBlock> {
    val lines = raw.replace("\r\n", "\n").lines()
    val blocks = mutableListOf<MdBlock>()
    var i = 0
    while (i < lines.size) {
        val line = lines[i]
        val trimmed = line.trim()
        when {
            trimmed.startsWith("```") -> {
                val lang = trimmed.removePrefix("```").trim().lowercase()
                val buf = mutableListOf<String>()
                i++
                while (i < lines.size && !lines[i].trim().startsWith("```")) {
                    buf.add(lines[i])
                    i++
                }
                blocks.add(MdBlock.CodeBlock(lang, buf.joinToString("\n")))
            }
            trimmed.matches(Regex("^---+$|^\\*\\*\\*+$")) -> {
                blocks.add(MdBlock.Divider)
            }
            trimmed.startsWith("### ") -> {
                blocks.add(MdBlock.Heading(3, trimmed.removePrefix("### ").trim()))
            }
            trimmed.startsWith("## ") -> {
                blocks.add(MdBlock.Heading(2, trimmed.removePrefix("## ").trim()))
            }
            trimmed.startsWith("# ") -> {
                blocks.add(MdBlock.Heading(1, trimmed.removePrefix("# ").trim()))
            }
            trimmed.startsWith("|") && i + 1 < lines.size && lines[i + 1].trim().contains("---") -> {
                val headers = trimmed.trim('|').split('|').map { it.trim() }
                val rows = mutableListOf<List<String>>()
                i += 2
                while (i < lines.size && lines[i].trim().startsWith("|")) {
                    rows.add(lines[i].trim().trim('|').split('|').map { it.trim() })
                    i++
                }
                i--
                blocks.add(MdBlock.Table(headers, rows))
            }
            trimmed.startsWith("> ") -> {
                blocks.add(MdBlock.Quote(trimmed.removePrefix("> ").trim()))
            }
            trimmed.startsWith("- ") || trimmed.startsWith("* ") -> {
                blocks.add(MdBlock.Bullet("•", trimmed.drop(2).trim()))
            }
            Regex("""^\d+\.\s+""").containsMatchIn(trimmed) -> {
                val dotIdx = trimmed.indexOf('.')
                val marker = trimmed.substring(0, dotIdx + 1)
                blocks.add(MdBlock.Bullet(marker, trimmed.substring(dotIdx + 1).trim()))
            }
            trimmed.isNotEmpty() -> {
                blocks.add(MdBlock.Paragraph(trimmed))
            }
        }
        i++
    }
    return blocks
}

@Composable
private fun renderInlineMarkdown(
    text: String,
    inlineCodeBg: Color,
    accent: Color
): AnnotatedString {
    return buildAnnotatedString {
        var idx = 0
        while (idx < text.length) {
            when {
                text.startsWith("**", idx) -> {
                    val end = text.indexOf("**", idx + 2)
                    if (end > idx) {
                        val startOut = length
                        append(text.substring(idx + 2, end))
                        addStyle(SpanStyle(fontWeight = FontWeight.SemiBold), startOut, length)
                        idx = end + 2
                    } else {
                        append(text[idx]); idx++
                    }
                }
                text.startsWith("~~", idx) -> {
                    val end = text.indexOf("~~", idx + 2)
                    if (end > idx) {
                        val startOut = length
                        append(text.substring(idx + 2, end))
                        addStyle(SpanStyle(textDecoration = TextDecoration.LineThrough), startOut, length)
                        idx = end + 2
                    } else {
                        append(text[idx]); idx++
                    }
                }
                text.startsWith("`", idx) -> {
                    val end = text.indexOf("`", idx + 1)
                    if (end > idx) {
                        val startOut = length
                        append(" ${text.substring(idx + 1, end)} ")
                        addStyle(
                            SpanStyle(
                                fontFamily = JetBrainsMonoFontFamily,
                                background = inlineCodeBg,
                                color = accent,
                                fontSize = 12.sp
                            ),
                            startOut,
                            length
                        )
                        idx = end + 1
                    } else {
                        append(text[idx]); idx++
                    }
                }
                text.startsWith("*", idx) && !text.startsWith("* ", idx) -> {
                    val end = text.indexOf("*", idx + 1)
                    if (end > idx) {
                        val startOut = length
                        append(text.substring(idx + 1, end))
                        addStyle(SpanStyle(fontStyle = FontStyle.Italic), startOut, length)
                        idx = end + 1
                    } else {
                        append(text[idx]); idx++
                    }
                }
                else -> {
                    append(text[idx])
                    idx++
                }
            }
        }
    }
}

@Composable
fun ProfMarkdownView(
    markdown: String,
    fontScale: Float = 1f,
    accent: Color = MaterialTheme.colorScheme.primary,
    modifier: Modifier = Modifier
) {
    val palette = ProfColors.current
    val blocks = remember(markdown) { parseMarkdownBlocks(markdown) }
    val bodySize = (14f * fontScale).sp
    val bodyLine = (21.5f * fontScale).sp

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        blocks.forEach { block ->
            when (block) {
                is MdBlock.Heading -> {
                    val size = when (block.level) {
                        1 -> (19f * fontScale).sp
                        2 -> (16f * fontScale).sp
                        else -> (14.5f * fontScale).sp
                    }
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = block.text,
                        color = palette.textMain,
                        fontFamily = if (block.level == 1) FrauncesFontFamily else MaterialTheme.typography.titleMedium.fontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = size,
                        lineHeight = (size.value * 1.3f).sp
                    )
                }
                is MdBlock.Paragraph -> {
                    Text(
                        text = renderInlineMarkdown(block.text, palette.bgMuted, accent),
                        color = palette.textMain,
                        fontSize = bodySize,
                        lineHeight = bodyLine
                    )
                }
                is MdBlock.Bullet -> {
                    Row(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = block.marker,
                            color = accent,
                            fontWeight = FontWeight.Bold,
                            fontSize = bodySize,
                            modifier = Modifier.width(if (block.marker == "•") 16.dp else 22.dp)
                        )
                        Text(
                            text = renderInlineMarkdown(block.text, palette.bgMuted, accent),
                            color = palette.textMain,
                            fontSize = bodySize,
                            lineHeight = bodyLine,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                is MdBlock.Quote -> {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(6.dp))
                            .background(palette.bgMuted.copy(alpha = 0.45f))
                    ) {
                        Box(
                            modifier = Modifier
                                .width(3.dp)
                                .height(28.dp)
                                .background(accent)
                        )
                        Text(
                            text = renderInlineMarkdown(block.text, palette.bgMuted, accent),
                            color = palette.textMuted,
                            fontStyle = FontStyle.Italic,
                            fontSize = bodySize,
                            lineHeight = bodyLine,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }
                }
                is MdBlock.CodeBlock -> {
                    if (block.language == "mermaid") {
                        MermaidDiagramCard(source = block.code, accent = accent)
                    } else {
                        CodeBlockCard(language = block.language, code = block.code)
                    }
                }
                is MdBlock.Table -> {
                    MarkdownTableCard(
                        headers = block.headers,
                        rows = block.rows,
                        accent = accent
                    )
                }
                MdBlock.Divider -> {
                    HorizontalDivider(color = palette.borderMain.copy(alpha = 0.6f))
                }
            }
        }
    }
}

@Composable
private fun CodeBlockCard(language: String, code: String) {
    val palette = ProfColors.current
    val clipboard = LocalClipboardManager.current
    var copied by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(CodeBlockBg)
            .border(1.dp, palette.borderMain, RoundedCornerShape(10.dp))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(Color.White.copy(alpha = 0.04f))
                .padding(start = 12.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = language.ifBlank { "code" }.uppercase(),
                fontFamily = JetBrainsMonoFontFamily,
                fontSize = 10.sp,
                color = CodeBlockText.copy(alpha = 0.6f),
                letterSpacing = 0.6.sp
            )
            IconButton(
                onClick = {
                    clipboard.setText(AnnotatedString(code))
                    copied = true
                }
            ) {
                Icon(
                    imageVector = if (copied) Icons.Rounded.Check else Icons.Outlined.ContentCopy,
                    contentDescription = "Copy code",
                    tint = if (copied) StatusEasy else CodeBlockText.copy(alpha = 0.7f),
                    modifier = Modifier.size(16.dp)
                )
            }
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 12.dp, vertical = 10.dp)
        ) {
            Text(
                text = code,
                fontFamily = JetBrainsMonoFontFamily,
                fontSize = 12.sp,
                lineHeight = 18.sp,
                color = CodeBlockText
            )
        }
    }
}

@Composable
private fun MermaidDiagramCard(source: String, accent: Color) {
    val palette = ProfColors.current
    var showRaw by remember { mutableStateOf(false) }
    val steps = remember(source) {
        source.lines()
            .map { it.trim() }
            .filter { it.isNotEmpty() && !it.startsWith("flowchart") && !it.startsWith("graph") && !it.startsWith("sequenceDiagram") }
            .take(8)
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(palette.bgMuted.copy(alpha = 0.55f))
            .border(1.dp, accent.copy(alpha = 0.35f), RoundedCornerShape(12.dp))
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(
                    imageVector = Icons.Outlined.AccountTree,
                    contentDescription = "Diagram",
                    tint = accent,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = "Diagram",
                    style = MaterialTheme.typography.titleSmall,
                    color = accent
                )
            }
            TextButton(onClick = { showRaw = !showRaw }) {
                Text(if (showRaw) "Visual" else "Source", fontSize = 11.sp)
            }
        }
        if (showRaw) {
            Text(
                text = source,
                fontFamily = JetBrainsMonoFontFamily,
                fontSize = 11.sp,
                lineHeight = 16.sp,
                color = palette.textMuted
            )
        } else {
            steps.forEach { step ->
                val cleaned = step
                    .replace(Regex("""\[""?([^\]"]+)""?\]"""), "[$1]")
                    .replace("-->", "  →  ")
                    .replace("->>", "  →  ")
                    .replace("->", "  →  ")
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = palette.bgCard,
                    tonalElevation = 1.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = cleaned,
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 11.5.sp,
                        lineHeight = 16.sp,
                        color = palette.textMain,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun MarkdownTableCard(headers: List<String>, rows: List<List<String>>, accent: Color) {
    val palette = ProfColors.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .clip(RoundedCornerShape(8.dp))
            .border(1.dp, palette.borderMain, RoundedCornerShape(8.dp))
    ) {
        Row(modifier = Modifier.background(palette.bgMuted)) {
            headers.forEach { header ->
                Text(
                    text = header,
                    style = MaterialTheme.typography.labelLarge,
                    color = palette.textMain,
                    modifier = Modifier
                        .width(136.dp)
                        .padding(horizontal = 10.dp, vertical = 8.dp)
                )
            }
        }
        rows.forEach { row ->
            HorizontalDivider(color = palette.borderMain.copy(alpha = 0.6f))
            Row(modifier = Modifier.background(palette.bgCard)) {
                headers.indices.forEach { colIdx ->
                    val cell = row.getOrNull(colIdx).orEmpty()
                    Text(
                        text = renderInlineMarkdown(cell, palette.bgMuted, accent),
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textMain,
                        modifier = Modifier
                            .width(136.dp)
                            .padding(horizontal = 10.dp, vertical = 8.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun CorrectionCornerCard(
    corrections: List<String>,
    modifier: Modifier = Modifier
) {
    if (corrections.isEmpty()) return
    val palette = ProfColors.current
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(WarningAmber.copy(alpha = 0.10f))
            .border(1.dp, WarningAmber.copy(alpha = 0.35f), RoundedCornerShape(10.dp))
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = Icons.Outlined.EditNote,
                contentDescription = "Correction corner",
                tint = WarningAmber,
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = "Correction corner",
                style = MaterialTheme.typography.labelMedium,
                color = WarningAmber
            )
        }
        corrections.forEach { line ->
            Text(
                text = renderInlineMarkdown(line, palette.bgMuted, WarningAmber),
                style = MaterialTheme.typography.bodySmall,
                color = palette.textMain
            )
        }
    }
}

@Composable
fun QuizScoreBadgeCard(
    score: Int,
    of: Int,
    selectedQuality: String?,
    onGrade: (ReviewQuality) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = ProfColors.current
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(palette.bgCard)
            .border(1.dp, palette.borderMain, RoundedCornerShape(12.dp))
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "Quiz Score",
                style = MaterialTheme.typography.titleSmall,
                color = palette.textMain
            )
            Surface(
                shape = RoundedCornerShape(999.dp),
                color = if (score >= of - 1) StatusEasy.copy(alpha = 0.16f) else WarningAmber.copy(alpha = 0.16f)
            ) {
                Text(
                    text = "$score / $of",
                    fontFamily = JetBrainsMonoFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp,
                    color = if (score >= of - 1) StatusEasy else WarningAmber,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                )
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            listOf(
                Triple(ReviewQuality.AGAIN, "Again (1d)", StatusAgain),
                Triple(ReviewQuality.GOOD, "Good", StatusGood),
                Triple(ReviewQuality.EASY, "Easy", StatusEasy)
            ).forEach { (quality, label, color) ->
                val isSelected = selectedQuality == quality.wireValue
                OutlinedButton(
                    onClick = { onGrade(quality) },
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = if (isSelected) color.copy(alpha = 0.18f) else Color.Transparent,
                        contentColor = if (isSelected) color else palette.textMain
                    ),
                    border = androidx.compose.foundation.BorderStroke(
                        1.dp,
                        if (isSelected) color else palette.borderMain
                    ),
                    modifier = Modifier.weight(1f)
                ) {
                    Text(label, fontSize = 11.sp, maxLines = 1)
                }
            }
        }
    }
}
