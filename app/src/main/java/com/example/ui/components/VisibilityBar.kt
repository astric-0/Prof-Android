package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AlignHorizontalLeft
import androidx.compose.material.icons.outlined.AlignHorizontalRight
import androidx.compose.material.icons.outlined.CallSplit
import androidx.compose.material.icons.outlined.Fullscreen
import androidx.compose.material.icons.outlined.FullscreenExit
import androidx.compose.material.icons.outlined.Layers
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.DockSide
import com.example.data.replyLengthPreset
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.ProfColors
import kotlin.math.roundToInt

/**
 * Collapsible quick-controls strip revealed on demand from the slim top bar.
 * Houses Floating Bubbles toggle, Over-other-apps Overlay toggle, Auto-Fork toggle,
 * Reply Depth (1-5) slider, and Tablet sidebar dock side toggle—without cluttering the screen at rest.
 */
@Composable
fun VisibilityBar(
    overlayBubblesEnabled: Boolean,
    immersiveFullscreen: Boolean,
    autoFork: Boolean,
    replyLength: Int,
    accentColor: Color,
    dockSide: DockSide,
    isTablet: Boolean,
    onToggleOverlayBubbles: () -> Unit,
    onToggleImmersiveFullscreen: () -> Unit,
    onToggleAutoFork: () -> Unit,
    onReplyLengthChange: (Int) -> Unit,
    onToggleDockSide: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = ProfColors.current
    val lengthPreset = replyLengthPreset(replyLength)

    Surface(
        color = palette.bgSidebar.copy(alpha = 0.96f),
        modifier = modifier
            .fillMaxWidth()
            .border(width = 0.5.dp, color = palette.borderMain)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 12.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FilterChip(
                selected = overlayBubblesEnabled,
                onClick = onToggleOverlayBubbles,
                label = {
                    Text(
                        text = if (overlayBubblesEnabled) "Bubbles ON" else "Floating Bubbles",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium
                    )
                },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Outlined.Layers,
                        contentDescription = "Toggle floating chat bubbles over other apps",
                        modifier = Modifier.size(16.dp)
                    )
                },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = accentColor.copy(alpha = 0.18f),
                    selectedLabelColor = accentColor,
                    selectedLeadingIconColor = accentColor
                ),
                modifier = Modifier.testTag("overlay_bubbles_toggle_chip")
            )

            FilterChip(
                selected = immersiveFullscreen,
                onClick = onToggleImmersiveFullscreen,
                label = {
                    Text(
                        text = if (immersiveFullscreen) "Fullscreen ON" else "Fullscreen",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium
                    )
                },
                leadingIcon = {
                    Icon(
                        imageVector = if (immersiveFullscreen) Icons.Outlined.FullscreenExit else Icons.Outlined.Fullscreen,
                        contentDescription = "Toggle notch-aware immersive fullscreen",
                        modifier = Modifier.size(16.dp)
                    )
                },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = accentColor.copy(alpha = 0.18f),
                    selectedLabelColor = accentColor,
                    selectedLeadingIconColor = accentColor
                ),
                modifier = Modifier.testTag("immersive_fullscreen_toggle_chip")
            )

            FilterChip(
                selected = autoFork,
                onClick = onToggleAutoFork,
                label = {
                    Text(
                        text = if (autoFork) "Auto-Fork ON" else "Auto-Fork",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium
                    )
                },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Outlined.CallSplit,
                        contentDescription = "Toggle Auto-Fork",
                        modifier = Modifier.size(16.dp)
                    )
                },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = accentColor.copy(alpha = 0.18f),
                    selectedLabelColor = accentColor,
                    selectedLeadingIconColor = accentColor
                ),
                modifier = Modifier.testTag("autofork_toggle_chip")
            )

            Box(
                modifier = Modifier
                    .width(1.dp)
                    .height(20.dp)
                    .background(palette.borderMain)
            )

            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "Len ${lengthPreset.level}/5 · ${lengthPreset.label}",
                    fontFamily = JetBrainsMonoFontFamily,
                    fontSize = 10.sp,
                    color = accentColor
                )
                Slider(
                    value = replyLength.toFloat(),
                    onValueChange = { onReplyLengthChange(it.roundToInt().coerceIn(1, 5)) },
                    valueRange = 1f..5f,
                    steps = 3,
                    colors = SliderDefaults.colors(
                        thumbColor = accentColor,
                        activeTrackColor = accentColor
                    ),
                    modifier = Modifier
                        .width(104.dp)
                        .testTag("quick_reply_length_slider")
                )
            }

            if (isTablet) {
                IconButton(
                    onClick = onToggleDockSide,
                    modifier = Modifier.testTag("dock_side_toggle")
                ) {
                    Icon(
                        imageVector = if (dockSide == DockSide.LEFT) Icons.Outlined.AlignHorizontalLeft else Icons.Outlined.AlignHorizontalRight,
                        contentDescription = "Switch sidebar dock side",
                        tint = palette.textMuted,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}
