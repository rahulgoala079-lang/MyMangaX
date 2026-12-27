package com.mangadost.app.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.List
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController
import com.mangadost.app.KotatsuSources
import com.mangadost.app.ui.components.MangaDostBottomBar

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(nav: NavHostController) {
    val pinnedCount = KotatsuSources.pinned.size
    val totalSources = KotatsuSources.all().size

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
                .padding(horizontal = 8.dp),
        ) {
            SettingsNavRow(
                icon = Icons.Default.Star,
                title = "Appearance",
                subtitle = "Theme, List mode, Language",
                onClick = { nav.navigate("settings/appearance") },
            )
            SettingsNavRow(
                icon = Icons.Default.List,
                title = "Manga sources",
                subtitle = "$pinnedCount of $totalSources on",
                onClick = { nav.navigate("settings/sources") },
            )
            SettingsNavRow(
                icon = Icons.Default.PlayArrow,
                title = "Reader settings",
                subtitle = "Read mode, Scale mode, Switch pages",
                onClick = { nav.navigate("settings/reader") },
            )
            SettingsNavRow(
                icon = Icons.Default.Refresh,
                title = "Storage and network",
                subtitle = "Storage usage, Proxy, Content preloading",
                onClick = { nav.navigate("settings/storage") },
            )
            SettingsNavRow(
                icon = Icons.Default.KeyboardArrowDown,
                title = "Downloads",
                subtitle = "Downloads folder, Download only via Wi-Fi",
                onClick = { nav.navigate("settings/downloads") },
            )
            SettingsNavRow(
                icon = Icons.Default.Notifications,
                title = "Check for new chapters",
                subtitle = "Look for updates, Notifications settings",
                onClick = { nav.navigate("settings/updates") },
            )
            SettingsNavRow(
                icon = Icons.Default.Settings,
                title = "Services",
                subtitle = "Suggestions, Synchronization, Tracking",
                onClick = { nav.navigate("settings/services") },
            )
            SettingsNavRow(
                icon = Icons.Default.Share,
                title = "Backup and restore",
                subtitle = "Create or restore a backup, Periodic backups",
                onClick = { nav.navigate("settings/backup") },
            )
            SettingsNavRow(
                icon = Icons.Default.Info,
                title = "About",
                subtitle = "Version 2.10",
                onClick = { nav.navigate("settings/about") },
            )
            SettingsNavRow(
                icon = Icons.Default.Build,
                title = "Debug",
                subtitle = "",
                onClick = { nav.navigate("settings/debug") },
            )
        }
    }
}

@Composable
private fun SettingsNavRow(icon: ImageVector, title: String, subtitle: String, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.width(20.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            if (subtitle.isNotBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}
