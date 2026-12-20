package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Quiz
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.LessonDoc
import com.example.data.ProfDoc
import com.example.data.REVIEW_LADDER_DAYS
import com.example.data.ReviewQuality
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.ProfColors
import com.example.ui.theme.StatusAgain
import com.example.ui.theme.StatusEasy
import com.example.ui.theme.StatusGood
import com.example.ui.theme.parseProfAccent

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LessonDetailPane(
    lesson: LessonDoc,
    prof: ProfDoc?,
    fontScale: Float,
    onClose: () -> Unit,
    onReview: () -> Unit,
    onResume: () -> Unit,
    onGrade: (ReviewQuality) -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = ProfColors.current
    val accent = parseProfAccent(prof?.accent)
    val stepIndex = lesson.reviewStep.toInt().coerceIn(0, REVIEW_LADDER_DAYS.lastIndex)

    Column(
        modifier = modifier
            .fillMaxHeight()
            .background(palette.bgSidebar)
            .statusBarsPadding()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 6.dp, top = 10.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "Lesson Note",
                style = MaterialTheme.typography.titleSmall,
                color = palette.textMuted
            )
            Row {
                IconButton(onClick = onDelete) {
                    Icon(
                        imageVector = Icons.Outlined.Delete,
                        contentDescription = "Delete lesson",
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(18.dp)
                    )
                }
                IconButton(onClick = onClose) {
                    Icon(
                        imageVector = Icons.Outlined.Close,
                        contentDescription = "Close lesson pane",
                        tint = palette.textMuted
                    )
                }
            }
        }

        HorizontalDivider(color = palette.borderMain)

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = lesson.title,
                style = MaterialTheme.typography.headlineSmall,
                color = palette.textMain
            )

            if (lesson.tags.isNotEmpty()) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    lesson.tags.forEach { tag ->
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = accent.copy(alpha = 0.14f)
                        ) {
                            Text(
                                text = "#$tag",
                                fontFamily = JetBrainsMonoFontFamily,
                                fontSize = 10.sp,
                                color = accent,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }
                }
            }

            // Spaced-Repetition Ladder Card
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(palette.bgCard)
                    .border(1.dp, palette.borderMain, RoundedCornerShape(12.dp))
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Review ladder", style = MaterialTheme.typography.labelMedium, color = palette.textMuted)
                    Text(
                        text = lesson.nextReviewDate?.let { "Next: $it" } ?: "Unscheduled",
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 10.sp,
                        color = accent
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    REVIEW_LADDER_DAYS.forEachIndexed { idx, days ->
                        val active = idx <= stepIndex
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(6.dp))
                                .background(if (active) accent.copy(alpha = 0.22f) else palette.bgMuted)
                                .padding(vertical = 5.dp)
                        ) {
                            Text(
                                text = "${days}d",
                                fontFamily = JetBrainsMonoFontFamily,
                                fontSize = 9.5.sp,
                                fontWeight = if (idx == stepIndex) FontWeight.Bold else FontWeight.Normal,
                                color = if (active) accent else palette.textMuted
                            )
                        }
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(
                        Triple(ReviewQuality.AGAIN, "Again", StatusAgain),
                        Triple(ReviewQuality.GOOD, "Good", StatusGood),
                        Triple(ReviewQuality.EASY, "Easy", StatusEasy)
                    ).forEach { (q, lbl, c) ->
                        OutlinedButton(
                            onClick = { onGrade(q) },
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = c),
                            border = androidx.compose.foundation.BorderStroke(1.dp, c.copy(alpha = 0.5f)),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(lbl, fontSize = 11.sp)
                        }
                    }
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = onReview,
                    colors = ButtonDefaults.buttonColors(containerColor = accent),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Outlined.Quiz, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.size(4.dp))
                    Text("Review Quiz")
                }
                OutlinedButton(
                    onClick = onResume,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Outlined.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.size(4.dp))
                    Text("Resume")
                }
            }

            HorizontalDivider(color = palette.borderMain)

            ProfMarkdownView(
                markdown = lesson.markdown,
                fontScale = fontScale,
                accent = accent
            )
        }
    }
}
