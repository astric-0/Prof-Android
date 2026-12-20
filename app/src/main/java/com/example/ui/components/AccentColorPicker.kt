package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Colorize
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.AccentMode
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.PresetAccentHexes
import com.example.ui.theme.ProfColors
import com.example.ui.theme.contrastOnAccent
import com.example.ui.theme.parseProfAccent
import com.example.ui.theme.rememberSystemAccentColor
import com.example.ui.theme.toHexRgb

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AccentSelectorSection(
    accentMode: AccentMode,
    customAccentHex: String,
    activeProfAccent: Color,
    onSelectMode: (AccentMode) -> Unit,
    onPickCustomHex: (String) -> Unit
) {
    val palette = ProfColors.current
    val systemAccent = rememberSystemAccentColor(isDark = palette.isDark)
    var showColorPicker by remember { mutableStateOf(false) }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Accent color", style = MaterialTheme.typography.labelMedium, color = palette.textMuted)

        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            AccentMode.entries.forEach { mode ->
                val dotColor = when (mode) {
                    AccentMode.SYSTEM -> systemAccent
                    AccentMode.CUSTOM -> parseProfAccent(customAccentHex, systemAccent)
                    AccentMode.PROF -> activeProfAccent
                }
                FilterChip(
                    selected = accentMode == mode,
                    onClick = {
                        if (mode == AccentMode.CUSTOM) {
                            onSelectMode(AccentMode.CUSTOM)
                            showColorPicker = true
                        } else {
                            onSelectMode(mode)
                        }
                    },
                    leadingIcon = {
                        Box(
                            modifier = Modifier
                                .size(12.dp)
                                .clip(CircleShape)
                                .background(dotColor)
                                .border(1.dp, palette.borderMain, CircleShape)
                        )
                    },
                    label = { Text(mode.label, fontSize = 12.sp) },
                    modifier = Modifier.testTag("accent_mode_${mode.wireValue}")
                )
            }
        }

        // Preset color swatches + Color Picker launcher
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            PresetAccentHexes.forEach { hex ->
                val swatchColor = parseProfAccent(hex)
                val selected = accentMode == AccentMode.CUSTOM &&
                    customAccentHex.equals(hex, ignoreCase = true)
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .size(30.dp)
                        .clip(CircleShape)
                        .background(swatchColor)
                        .border(
                            width = if (selected) 2.5.dp else 1.dp,
                            color = if (selected) palette.textMain else Color.Black.copy(alpha = 0.15f),
                            shape = CircleShape
                        )
                        .clickable { onPickCustomHex(hex) }
                        .testTag("accent_swatch_${hex.removePrefix("#").lowercase()}")
                ) {
                    if (selected) {
                        Icon(
                            imageVector = Icons.Outlined.Check,
                            contentDescription = "Selected accent $hex",
                            tint = contrastOnAccent(swatchColor),
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }

            // Custom Color Picker button
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .size(30.dp)
                    .clip(CircleShape)
                    .background(palette.bgMuted)
                    .border(1.dp, palette.borderMain, CircleShape)
                    .clickable { showColorPicker = true }
                    .testTag("open_color_picker_button")
            ) {
                Icon(
                    imageVector = Icons.Outlined.Colorize,
                    contentDescription = "Open custom color picker",
                    tint = palette.textMain,
                    modifier = Modifier.size(16.dp)
                )
            }
        }

        val currentHex = when (accentMode) {
            AccentMode.SYSTEM -> "Android default (${systemAccent.toHexRgb()})"
            AccentMode.CUSTOM -> "Custom (${customAccentHex.uppercase()})"
            AccentMode.PROF -> "Matching active Prof (${activeProfAccent.toHexRgb()})"
        }
        Text(
            text = currentHex,
            fontFamily = JetBrainsMonoFontFamily,
            fontSize = 11.sp,
            color = palette.textMuted
        )
    }

    if (showColorPicker) {
        AccentColorPickerDialog(
            initialHex = customAccentHex,
            systemAccent = systemAccent,
            onDismiss = { showColorPicker = false },
            onResetToDefault = {
                onSelectMode(AccentMode.SYSTEM)
                showColorPicker = false
            },
            onConfirm = { pickedHex ->
                onPickCustomHex(pickedHex)
                showColorPicker = false
            }
        )
    }
}

@Composable
fun AccentColorPickerDialog(
    initialHex: String,
    systemAccent: Color,
    onDismiss: () -> Unit,
    onResetToDefault: () -> Unit,
    onConfirm: (String) -> Unit
) {
    val palette = ProfColors.current
    val initialColor = remember(initialHex) { parseProfAccent(initialHex, systemAccent) }
    val initialHsv = remember(initialColor) {
        FloatArray(3).also { android.graphics.Color.colorToHSV(initialColor.toArgb(), it) }
    }

    var hue by remember { mutableFloatStateOf(initialHsv[0].coerceIn(0f, 360f)) }
    var sat by remember { mutableFloatStateOf(initialHsv[1].coerceIn(0.1f, 1f)) }
    var value by remember { mutableFloatStateOf(initialHsv[2].coerceIn(0.25f, 1f)) }
    var hexInput by remember { mutableStateOf(initialColor.toHexRgb()) }

    val previewColor = remember(hue, sat, value) { Color.hsv(hue, sat, value) }

    fun syncHexFromHsv() {
        hexInput = Color.hsv(hue, sat, value).toHexRgb()
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = palette.bgCard,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(previewColor)
                        .border(2.dp, palette.borderMain, CircleShape)
                )
                Column {
                    Text("Pick accent color", style = MaterialTheme.typography.titleMedium, color = palette.textMain)
                    Text(
                        text = previewColor.toHexRgb(),
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 11.sp,
                        color = palette.textMuted
                    )
                }
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                // Hue slider
                GradientPickerBar(
                    label = "Hue",
                    fraction = (hue / 360f).coerceIn(0f, 1f),
                    brush = Brush.horizontalGradient(
                        listOf(
                            Color.Red,
                            Color.Yellow,
                            Color.Green,
                            Color.Cyan,
                            Color.Blue,
                            Color.Magenta,
                            Color.Red
                        )
                    ),
                    onFractionChange = {
                        hue = (it * 360f).coerceIn(0f, 360f)
                        syncHexFromHsv()
                    }
                )

                // Saturation slider
                GradientPickerBar(
                    label = "Saturation",
                    fraction = sat.coerceIn(0f, 1f),
                    brush = Brush.horizontalGradient(
                        listOf(
                            Color.hsv(hue, 0f, value),
                            Color.hsv(hue, 1f, value)
                        )
                    ),
                    onFractionChange = {
                        sat = it.coerceIn(0f, 1f)
                        syncHexFromHsv()
                    }
                )

                // Brightness slider
                GradientPickerBar(
                    label = "Brightness",
                    fraction = ((value - 0.2f) / 0.8f).coerceIn(0f, 1f),
                    brush = Brush.horizontalGradient(
                        listOf(
                            Color.hsv(hue, sat, 0.2f),
                            Color.hsv(hue, sat, 1f)
                        )
                    ),
                    onFractionChange = {
                        value = (0.2f + it * 0.8f).coerceIn(0.2f, 1f)
                        syncHexFromHsv()
                    }
                )

                // Hex input
                OutlinedTextField(
                    value = hexInput,
                    onValueChange = { raw ->
                        hexInput = raw.take(7)
                        val cleaned = raw.trim().removePrefix("#")
                        if (cleaned.length == 6 && cleaned.all { it in '0'..'9' || it in 'a'..'f' || it in 'A'..'F' }) {
                            val parsed = parseProfAccent("#$cleaned", previewColor)
                            val hsv = FloatArray(3)
                            android.graphics.Color.colorToHSV(parsed.toArgb(), hsv)
                            hue = hsv[0]
                            sat = hsv[1]
                            value = hsv[2].coerceAtLeast(0.2f)
                        }
                    },
                    label = { Text("Hex color") },
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = JetBrainsMonoFontFamily),
                    modifier = Modifier.fillMaxWidth().testTag("accent_hex_input")
                )

                // Sample preview chip
                Surface(
                    color = previewColor,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Preview accent on button",
                        color = contrastOnAccent(previewColor),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                    )
                }

                TextButton(
                    onClick = onResetToDefault,
                    modifier = Modifier.align(Alignment.Start)
                ) {
                    Icon(Icons.Outlined.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Reset to Android default")
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(previewColor.toHexRgb()) },
                colors = ButtonDefaults.buttonColors(
                    containerColor = previewColor,
                    contentColor = contrastOnAccent(previewColor)
                ),
                modifier = Modifier.testTag("confirm_accent_color_button")
            ) {
                Text("Apply")
            }
        }
    )
}

@Composable
private fun GradientPickerBar(
    label: String,
    fraction: Float,
    brush: Brush,
    onFractionChange: (Float) -> Unit
) {
    val palette = ProfColors.current
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = palette.textMuted)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(34.dp)
                .pointerInput(Unit) {
                    detectTapGestures { offset ->
                        if (size.width > 0) {
                            onFractionChange((offset.x / size.width.toFloat()).coerceIn(0f, 1f))
                        }
                    }
                }
                .pointerInput(Unit) {
                    detectHorizontalDragGestures { change, _ ->
                        change.consume()
                        if (size.width > 0) {
                            onFractionChange((change.position.x / size.width.toFloat()).coerceIn(0f, 1f))
                        }
                    }
                }
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val trackH = 14.dp.toPx()
                val trackTop = (size.height - trackH) / 2f
                drawRoundRect(
                    brush = brush,
                    topLeft = Offset(0f, trackTop),
                    size = androidx.compose.ui.geometry.Size(size.width, trackH),
                    cornerRadius = CornerRadius(trackH / 2f, trackH / 2f)
                )
                val thumbX = (fraction * size.width).coerceIn(10.dp.toPx(), (size.width - 10.dp.toPx()).coerceAtLeast(10.dp.toPx()))
                val thumbY = size.height / 2f
                drawCircle(color = Color.Black.copy(alpha = 0.28f), radius = 12.dp.toPx(), center = Offset(thumbX, thumbY))
                drawCircle(color = Color.White, radius = 10.dp.toPx(), center = Offset(thumbX, thumbY))
                drawCircle(color = palette.textMain, radius = 6.dp.toPx(), center = Offset(thumbX, thumbY))
            }
        }
    }
}
