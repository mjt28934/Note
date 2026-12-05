package com.mjt.pocketnotes.ui.settings

import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mjt.pocketnotes.data.AccentChoices
import com.mjt.pocketnotes.data.NoteLayout
import com.mjt.pocketnotes.data.ThemeMode
import com.mjt.pocketnotes.ui.app.AppState
import com.mjt.pocketnotes.ui.components.ScreenHeader
import com.mjt.pocketnotes.ui.theme.LocalAppColors
import com.mjt.pocketnotes.ui.theme.Radii

@Composable
fun SettingsScreen(state: AppState) {
    val colors = LocalAppColors.current
    val prefs = state.prefs
    val context = LocalContext.current

    Column(
        Modifier.fillMaxSize().background(colors.background).statusBarsPadding()
            .verticalScroll(rememberScrollState()),
    ) {
        ScreenHeader("Settings", onBack = { state.back() })

        Group("Appearance") {
            SettingLabel("Theme")
            Row(horizontalArrangement = Arrangement.spacedBy(7.dp), modifier = Modifier.padding(top = 8.dp)) {
                ThemeMode.entries.forEach { mode ->
                    Option(
                        label = mode.name,
                        selected = prefs.themeMode == mode,
                        onClick = { prefs.updateTheme(mode) },
                    )
                }
            }

            Spacer(Modifier.height(18.dp))
            SettingLabel("Accent")
            Row(
                horizontalArrangement = Arrangement.spacedBy(11.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(top = 10.dp),
            ) {
                AccentChoices.forEach { (name, color) ->
                    val selected = prefs.accentName == name
                    Box(
                        Modifier
                            .size(28.dp)
                            .clip(CircleShape)
                            .background(color)
                            .border(
                                if (selected) 2.dp else 0.dp,
                                if (selected) colors.textPrimary else androidx.compose.ui.graphics.Color.Transparent,
                                CircleShape,
                            )
                            .clickable { prefs.updateAccent(name) },
                        contentAlignment = Alignment.Center,
                    ) {
                        if (selected) {
                            androidx.compose.material3.Icon(
                                Icons.Default.Check, name,
                                tint = if (name == "Amber") androidx.compose.ui.graphics.Color.Black else androidx.compose.ui.graphics.Color.White,
                                modifier = Modifier.size(14.dp),
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(18.dp))
            SettingLabel("Text size")
            Slider(
                value = prefs.textScale,
                onValueChange = { prefs.updateTextScale(it) },
                valueRange = 0.85f..1.3f,
                steps = 2,
                colors = SliderDefaults.colors(
                    thumbColor = colors.accent,
                    activeTrackColor = colors.accent,
                    inactiveTrackColor = colors.outline,
                ),
                modifier = Modifier.padding(top = 4.dp),
            )
        }

        Divider()

        Group("Writing") {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    SettingLabel("Default layout")
                    Text("Used on the home screen", color = colors.textTertiary, fontSize = 11.5.sp)
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(7.dp), modifier = Modifier.padding(top = 10.dp)) {
                NoteLayout.entries.forEach { layout ->
                    Option(layout.label, prefs.layout == layout) { prefs.updateLayout(layout) }
                }
            }

            Spacer(Modifier.height(18.dp))
            Toggle(
                title = "Reduce motion",
                subtitle = "Shortens transitions and removes staggered reveals",
                checked = prefs.reduceMotion,
                onChange = { prefs.updateReduceMotion(it) },
            )
        }

        Divider()

        Group("Your name") {
            Text(
                "Used in the greeting. Leave blank to keep it simple.",
                color = colors.textTertiary,
                fontSize = 11.5.sp,
            )
            Spacer(Modifier.height(8.dp))
            androidx.compose.material3.OutlinedTextField(
                value = prefs.welcomeName,
                onValueChange = { prefs.updateWelcomeName(it) },
                placeholder = { Text("First name", color = colors.textTertiary) },
                singleLine = true,
                shape = Radii.sm,
                modifier = Modifier.fillMaxWidth(),
                colors = androidx.compose.material3.OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = colors.accent.copy(alpha = 0.5f),
                    unfocusedBorderColor = colors.outline,
                    cursorColor = colors.accent,
                ),
                textStyle = androidx.compose.ui.text.TextStyle(color = colors.textPrimary),
            )
        }

        Divider()

        Group("Data") {
            Row(
                Modifier
                    .fillMaxWidth()
                    .clip(Radii.sm)
                    .clickable {
                        val text = state.exportText()
                        val intent = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_TEXT, text)
                            putExtra(Intent.EXTRA_SUBJECT, "Pocket Notes export")
                        }
                        context.startActivity(Intent.createChooser(intent, "Share notes"))
                    }
                    .padding(vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text("Export notes", color = colors.textPrimary, style = MaterialTheme.typography.bodyLarge)
                    Text(
                        "Shares a Markdown copy through any app, including files",
                        color = colors.textTertiary,
                        fontSize = 11.5.sp,
                    )
                }
            }
            Text(
                "All notes are stored only on this device. Nothing is uploaded.",
                color = colors.textTertiary,
                fontSize = 11.5.sp,
                modifier = Modifier.padding(top = 6.dp),
            )
        }

        Group("About") {
            Text("Pocket Notes", color = colors.textPrimary, style = MaterialTheme.typography.bodyLarge)
            Text("Version 0.4 \u00B7 local-first, offline", color = colors.textTertiary, fontSize = 11.5.sp)
            Spacer(Modifier.height(6.dp))
            Text(
                "Markdown formatting is supported throughout. Release notes and remaining work are in the README.",
                color = colors.textTertiary,
                fontSize = 11.5.sp,
            )
        }

        Spacer(Modifier.height(40.dp))
    }
}

@Composable
private fun Group(title: String, content: @Composable ColumnScope.() -> Unit) {
    val colors = LocalAppColors.current
    Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 16.dp)) {
        Text(
            title.uppercase(),
            color = colors.textTertiary,
            fontSize = 10.5.sp,
            letterSpacing = 1.2.sp,
            modifier = Modifier.padding(bottom = 12.dp),
        )
        content()
    }
}

@Composable
private fun SettingLabel(text: String) {
    Text(text, color = LocalAppColors.current.textPrimary, style = MaterialTheme.typography.bodyLarge)
}

@Composable
private fun Divider() {
    Box(Modifier.fillMaxWidth().padding(horizontal = 20.dp).height(1.dp).background(LocalAppColors.current.outline))
}

@Composable
private fun Option(label: String, selected: Boolean, onClick: () -> Unit) {
    val colors = LocalAppColors.current
    Box(
        Modifier
            .clip(Radii.pill)
            .background(if (selected) colors.accentSoft else colors.surface)
            .border(1.dp, if (selected) colors.accent.copy(alpha = 0.45f) else colors.outline, Radii.pill)
            .clickable(onClick = onClick)
            .padding(horizontal = 13.dp, vertical = 7.dp),
    ) {
        Text(
            label,
            color = if (selected) colors.accent else colors.textSecondary,
            fontSize = 12.5.sp,
        )
    }
}

@Composable
private fun Toggle(title: String, subtitle: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    val colors = LocalAppColors.current
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, color = colors.textPrimary, style = MaterialTheme.typography.bodyLarge)
            Text(subtitle, color = colors.textTertiary, fontSize = 11.5.sp)
        }
        Switch(
            checked = checked,
            onCheckedChange = onChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = colors.onAccent,
                checkedTrackColor = colors.accent,
                uncheckedThumbColor = colors.textTertiary,
                uncheckedTrackColor = colors.surfaceSunken,
                uncheckedBorderColor = colors.outline,
            ),
        )
    }
}
