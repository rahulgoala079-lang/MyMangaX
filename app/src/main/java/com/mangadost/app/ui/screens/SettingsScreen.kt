package com.mangadost.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController
import com.mangadost.app.Prefs
import com.mangadost.app.ui.components.MangaDostBottomBar
import com.mangadost.app.ui.theme.THEME_DARK
import com.mangadost.app.ui.theme.THEME_LIGHT
import com.mangadost.app.ui.theme.THEME_SYSTEM
import com.mangadost.app.ui.theme.ThemeState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(nav: NavHostController) {
    val ctx = LocalContext.current
    var theme by remember { mutableStateOf(Prefs.theme(ctx)) }
    var autoScroll by remember { mutableStateOf(Prefs.autoScroll(ctx)) }
    var twoPages by remember { mutableStateOf(Prefs.twoPages(ctx)) }
    var colorFix by remember { mutableStateOf(Prefs.colorCorrection(ctx)) }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { Text("Settings", style = MaterialTheme.typography.headlineSmall) },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
            )
        },
        bottomBar = { MangaDostBottomBar(nav, "settings") },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 4.dp),
        ) {
            SettingsSection(title = "Appearance") {
                Text("Theme", style = MaterialTheme.typography.bodyLarge)
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(
                        THEME_DARK to "Dark",
                        THEME_LIGHT to "Light",
                        THEME_SYSTEM to "System",
                    ).forEach { (id, label) ->
                        FilterChip(
                            selected = theme == id,
                            onClick = {
                                theme = id
                                Prefs.setTheme(ctx, id)
                                ThemeState.mode = id
                            },
                            label = { Text(label) },
                            shape = RoundedCornerShape(50),
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primary,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                            ),
                        )
                    }
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "Dark is the default. System follows your phone's light or dark mode.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            SettingsSection(title = "Reader") {
                SwitchRow(
                    title = "Automatic scroll",
                    subtitle = "Slowly scroll webtoon chapters and turn pages for you.",
                    checked = autoScroll,
                    onCheckedChange = {
                        autoScroll = it
                        Prefs.setAutoScroll(ctx, it)
                    },
                )
                SwitchRow(
                    title = "Two pages in landscape",
                    subtitle = "Show two pages side by side when the phone is rotated (beta).",
                    checked = twoPages,
                    onCheckedChange = {
                        twoPages = it
                        Prefs.setTwoPages(ctx, it)
                    },
                )
                SwitchRow(
                    title = "Color correction",
                    subtitle = "Brighten and warm up scanned pages.",
                    checked = colorFix,
                    onCheckedChange = {
                        colorFix = it
                        Prefs.setColorCorrection(ctx, it)
                    },
                )
                Text(
                    text = "The reading mode (Standard, Right-to-left, Vertical, Webtoon) is saved per manga from the reader menu.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            SettingsSection(title = "About") {
                Text("MangaDost 2.0", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "A clean, ad-free manga reader. Sources: MangaDex and Atsu.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
private fun SettingsSection(title: String, content: @Composable () -> Unit) {
    Column(Modifier.fillMaxWidth().padding(top = 12.dp)) {
        Text(
            text = title.uppercase(),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(start = 4.dp, bottom = 8.dp),
        )
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surface,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(Modifier.padding(16.dp)) { content() }
        }
    }
}

@Composable
private fun SwitchRow(title: String, subtitle: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
