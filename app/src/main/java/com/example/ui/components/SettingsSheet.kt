package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.DockSide
import com.example.data.PreferencesDoc
import com.example.data.ProfDoc
import com.example.data.ProfThemeMode
import com.example.data.replyLengthPreset
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.ProfColors
import com.example.ui.theme.parseProfAccent
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsSheet(
    prefs: PreferencesDoc,
    allProfs: List<ProfDoc>,
    customProfs: List<ProfDoc>,
    bubblesEnabled: Boolean,
    userEmail: String?,
    onDismiss: () -> Unit,
    onSetTheme: (ProfThemeMode) -> Unit,
    onSetFontScale: (Double) -> Unit,
    onSetReplyLength: (Int) -> Unit,
    onSetBubblesEnabled: (Boolean) -> Unit,
    onSetAutoFork: (Boolean) -> Unit,
    onSetDefaultProf: (String) -> Unit,
    onSetDockSide: (DockSide) -> Unit,
    onDeleteCustomProf: (String) -> Unit,
    onSignOut: () -> Unit
) {
    val palette = ProfColors.current
    val activeTheme = ProfThemeMode.fromWire(prefs.theme)
    val activeDock = DockSide.fromWire(prefs.dockSide)
    val lengthPreset = replyLengthPreset(prefs.replyLength.toInt())

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = palette.bgCard
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Settings", style = MaterialTheme.typography.headlineSmall, color = palette.textMain)
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Outlined.Close, contentDescription = "Close settings", tint = palette.textMuted)
                }
            }

            // Appearance
            SettingsSection("Appearance") {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ProfThemeMode.entries.forEach { mode ->
                        FilterChip(
                            selected = activeTheme == mode,
                            onClick = { onSetTheme(mode) },
                            label = { Text(mode.label, fontSize = 12.sp) },
                            modifier = Modifier.testTag("theme_${mode.wireValue}")
                        )
                    }
                }
                Spacer(Modifier.height(4.dp))
                Text("Text scale", style = MaterialTheme.typography.labelMedium, color = palette.textMuted)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(0.88 to "Compact", 1.0 to "Normal", 1.14 to "Large").forEach { (scale, label) ->
                        FilterChip(
                            selected = kotlin.math.abs(prefs.fontScale - scale) < 0.05,
                            onClick = { onSetFontScale(scale) },
                            label = { Text(label, fontSize = 12.sp) }
                        )
                    }
                }
            }

            HorizontalDivider(color = palette.borderMain)

            // Bubbles & Layout (replaces Ghost Mode / Pin)
            SettingsSection("Chat Bubbles & Layout") {
                ToggleRow(
                    title = "Floating session bubbles",
                    subtitle = "Draggable Messenger-style chat heads to switch, pin, or create sessions.",
                    checked = bubblesEnabled,
                    onCheckedChange = onSetBubblesEnabled
                )
                Text(
                    text = "Default reply depth: ${lengthPreset.level}/5 · ${lengthPreset.label}",
                    fontFamily = JetBrainsMonoFontFamily,
                    fontSize = 11.sp,
                    color = palette.textMuted
                )
                Slider(
                    value = prefs.replyLength.toFloat(),
                    onValueChange = { onSetReplyLength(it.roundToInt().coerceIn(1, 5)) },
                    valueRange = 1f..5f,
                    steps = 3
                )
                Text("Tablet sidebar dock side", style = MaterialTheme.typography.labelMedium, color = palette.textMuted)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    DockSide.entries.forEach { side ->
                        FilterChip(
                            selected = activeDock == side,
                            onClick = { onSetDockSide(side) },
                            label = { Text(side.label) }
                        )
                    }
                }
            }

            HorizontalDivider(color = palette.borderMain)

            // Tutoring defaults
            SettingsSection("Tutoring & Personas") {
                ToggleRow(
                    title = "Auto-Fork tangents",
                    subtitle = "Spin side/new topics into separate bubble sessions with Undo.",
                    checked = prefs.autoFork,
                    onCheckedChange = onSetAutoFork
                )
                Text("Default professor", style = MaterialTheme.typography.labelMedium, color = palette.textMuted)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilterChip(
                        selected = prefs.defaultProfId == "auto",
                        onClick = { onSetDefaultProf("auto") },
                        label = { Text("Auto", fontSize = 12.sp) }
                    )
                    allProfs.take(4).forEach { prof ->
                        FilterChip(
                            selected = prefs.defaultProfId == prof.id,
                            onClick = { onSetDefaultProf(prof.id) },
                            label = { Text(prof.name, fontSize = 12.sp) }
                        )
                    }
                }
                if (customProfs.isNotEmpty()) {
                    customProfs.forEach { prof ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("${prof.name} — ${prof.title}", style = MaterialTheme.typography.bodySmall, color = palette.textMain)
                            IconButton(onClick = { onDeleteCustomProf(prof.id) }) {
                                Icon(Icons.Outlined.Delete, contentDescription = "Remove ${prof.name}", tint = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                }
            }

            HorizontalDivider(color = palette.borderMain)

            // Account
            SettingsSection("Account") {
                if (!userEmail.isNullOrBlank()) {
                    Text(
                        text = "Signed in as $userEmail",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textMuted
                    )
                }
                OutlinedButton(
                    onClick = {
                        onDismiss()
                        onSignOut()
                    },
                    modifier = Modifier.fillMaxWidth().testTag("sign_out_button")
                ) {
                    Icon(Icons.AutoMirrored.Outlined.Logout, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.size(8.dp))
                    Text("Sign out")
                }
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddCustomProfSheet(
    onDismiss: () -> Unit,
    onSave: (name: String, title: String, accent: String, description: String, keywords: String, hint: String) -> Unit
) {
    val palette = ProfColors.current
    var name by remember { mutableStateOf("") }
    var title by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var keywords by remember { mutableStateOf("") }
    var hint by remember { mutableStateOf("") }
    val accents = listOf("#0d9488", "#d97706", "#7c3aed", "#e11d48", "#2563eb", "#16a34a")
    var selectedAccent by remember { mutableStateOf(accents.first()) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = palette.bgCard
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text("Create Custom Prof", style = MaterialTheme.typography.headlineSmall, color = palette.textMain)
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text("Name (e.g. Hist, Bio)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = title,
                onValueChange = { title = it },
                label = { Text("Title (e.g. World History Professor)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("Accent", style = MaterialTheme.typography.labelMedium, color = palette.textMuted)
                accents.forEach { hex ->
                    val color = parseProfAccent(hex)
                    Box(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .size(30.dp)
                            .clip(CircleShape)
                            .background(color)
                            .border(
                                width = if (selectedAccent == hex) 2.5.dp else 0.dp,
                                color = if (selectedAccent == hex) palette.textMain else Color.Transparent,
                                shape = CircleShape
                            )
                            .clickable { selectedAccent = hex }
                    )
                }
            }
            OutlinedTextField(
                value = description,
                onValueChange = { description = it },
                label = { Text("Short description") },
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = keywords,
                onValueChange = { keywords = it },
                label = { Text("Routing keywords (comma-separated)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = hint,
                onValueChange = { hint = it },
                label = { Text("Teaching style / system hint") },
                minLines = 3,
                modifier = Modifier.fillMaxWidth()
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                TextButton(onClick = onDismiss) { Text("Cancel") }
                Button(
                    enabled = name.isNotBlank() && hint.isNotBlank(),
                    onClick = {
                        onSave(name, title, selectedAccent, description, keywords, hint)
                        onDismiss()
                    }
                ) {
                    Text("Save Prof")
                }
            }
            Spacer(Modifier.height(20.dp))
        }
    }
}

@Composable
private fun SettingsSection(title: String, content: @Composable () -> Unit) {
    val palette = ProfColors.current
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(title, style = MaterialTheme.typography.titleSmall, color = palette.textMain)
        content()
    }
}

@Composable
private fun ToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    val palette = ProfColors.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, style = MaterialTheme.typography.bodyMedium, color = palette.textMain)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = palette.textMuted)
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
