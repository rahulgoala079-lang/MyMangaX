package com.mangadost.app.ui.screens

import android.content.Context
import android.os.StatFs
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController
import com.mangadost.app.Backup
import com.mangadost.app.Bookmarks
import com.mangadost.app.Downloads
import com.mangadost.app.History
import com.mangadost.app.KotatsuSources
import com.mangadost.app.Library
import com.mangadost.app.Prefs
import com.mangadost.app.ui.theme.THEME_DARK
import com.mangadost.app.ui.theme.THEME_LIGHT
import com.mangadost.app.ui.theme.THEME_SYSTEM
import com.mangadost.app.ui.theme.ThemeState
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsPage(title: String, nav: NavHostController, content: @Composable ColumnScope.() -> Unit) {
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { Text(title, style = MaterialTheme.typography.headlineSmall) },
                navigationIcon = {
                    IconButton(onClick = { nav.popBackStack() }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
            )
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
            content = content,
        )
    }
}

@Composable
private fun Divider() {
    HorizontalDivider(Modifier.padding(vertical = 8.dp), color = MaterialTheme.colorScheme.outlineVariant)
}

@Composable
fun PrefSwitch(title: String, subtitle: String = "", key: String, default: Boolean = false) {
    val ctx = LocalContext.current
    var checked by remember { mutableStateOf(Prefs.bool(ctx, key, default)) }
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            if (subtitle.isNotBlank()) {
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Switch(checked = checked, onCheckedChange = {
            checked = it
            Prefs.setBool(ctx, key, it)
        })
    }
}

@Composable
fun ValueRow(title: String, value: String, onClick: (() -> Unit)? = null) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(vertical = 10.dp),
    ) {
        Text(title, style = MaterialTheme.typography.bodyLarge)
        if (value.isNotBlank()) {
            Text(value, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun PrefChipRow(title: String, key: String, default: String, options: List<Pair<String, String>>) {
    val ctx = LocalContext.current
    var selected by remember { mutableStateOf(Prefs.str(ctx, key, default)) }
    Column(Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
        Text(title, style = MaterialTheme.typography.bodyLarge)
        Spacer(Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            options.forEach { (id, label) ->
                FilterChip(
                    selected = selected == id,
                    onClick = {
                        selected = id
                        Prefs.setStr(ctx, key, id)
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
    }
}

// ------------------------------------------------------------------ Appearance

@Composable
fun AppearanceSettingsScreen(nav: NavHostController) {
    val ctx = LocalContext.current
    var theme by remember { mutableStateOf(Prefs.theme(ctx)) }
    SettingsPage("Appearance", nav) {
        ValueRow("Color scheme", "Charcoal & Crimson")
        Column(Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
            Text("Theme", style = MaterialTheme.typography.bodyLarge)
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(THEME_DARK to "Dark", THEME_LIGHT to "Light", THEME_SYSTEM to "System").forEach { (id, label) ->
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
        }
        PrefSwitch("Black", "Uses less power on AMOLED screens", "black_theme")
        ValueRow("Language", "Follow system (English)")
        Divider()
        PrefChipRow("List mode", "list_mode", "grid", listOf("grid" to "Grid", "list" to "List"))
        PrefSwitch("Show quick filters", "Filter manga lists by genre / status", "quick_filters", true)
        PrefSwitch("Show reading progress indicators", "Percent read on covers", "progress_indicators", true)
        ValueRow("Badges in lists", "Saved manga, Favourites")
        PrefSwitch("Collapse long description", "Show a Read more button on the synopsis", "collapse_desc", true)
        PrefSwitch("Show pages thumbnails", "Enable the Pages tab on the details screen", "pages_thumbnails")
        ValueRow("Default tab", "Last used")
        Divider()
        PrefSwitch("Show floating Continue button", "Continue reading in one click", "floating_continue", true)
        PrefSwitch("Show labels in navigation bar", "", "nav_labels", true)
        PrefSwitch("Pin navigation UI", "Do not hide navigation bar and search on scroll", "pin_nav")
        PrefSwitch("Exit confirmation", "Press Back twice to exit the app", "exit_confirm")
        PrefSwitch("Show recent manga shortcuts", "Recent manga on long press of the app icon", "recent_shortcuts", true)
        Divider()
        PrefSwitch("Protect the app", "Ask for password when starting MangaDost", "protect_app")
        ValueRow("Screenshot policy", "Not set")
        Spacer(Modifier.height(24.dp))
    }
}

// ------------------------------------------------------------------ Manga sources

@Composable
fun MangaSourcesSettingsScreen(nav: NavHostController) {
    val ctx = LocalContext.current
    val total = remember { KotatsuSources.all().size }
    val pinned = KotatsuSources.pinned.size
    var sortDialog by remember { mutableStateOf(false) }
    var incognitoDialog by remember { mutableStateOf(false) }
    var sortOrder by remember { mutableStateOf(Prefs.str(ctx, "sources_sort", "manual")) }
    var incognito by remember { mutableStateOf(Prefs.str(ctx, "nsfw_incognito", "ask")) }
    var nsfwOff by remember { mutableStateOf(Prefs.bool(ctx, "nsfw_disable", false)) }

    SettingsPage("Manga sources", nav) {
        ValueRow(
            title = "Sorting order",
            value = sortLabel(sortOrder),
            onClick = { sortDialog = true },
        )
        PrefSwitch("Show in grid view", "", "sources_grid", true)
        ValueRow(
            title = "Manage sources",
            value = "$pinned items",
            onClick = { nav.navigate("settings/manage-sources") },
        )
        PrefSwitch("Enable all manga sources", "All available manga sources will be enabled permanently", "enable_all_sources")
        ValueRow(
            title = "Sources catalog",
            value = "Available: $total",
            onClick = { nav.navigate("settings/sources-catalog") },
        )
        Divider()
        Row(
            modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f).padding(end = 12.dp)) {
                Text("Disable NSFW", style = MaterialTheme.typography.bodyLarge)
                Text(
                    "Disable NSFW sources and hide adult manga from lists if possible",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Switch(checked = nsfwOff, onCheckedChange = {
                nsfwOff = it
                Prefs.setBool(ctx, "nsfw_disable", it)
                com.mangadost.app.Nsfw.hideAdult = it
            })
        }
        ValueRow(
            title = "Incognito mode for NSFW manga",
            value = incognitoLabel(incognito),
            onClick = { incognitoDialog = true },
        )
        PrefSwitch("Highlight dangerous genres", "Highlight genres that may be inappropriate for most users", "dangerous_genres", true)
        PrefSwitch("Choose mirror automatically", "Automatically switch domains for manga sources on errors", "auto_mirror")
        PrefSwitch("Handle links", "Handle manga links from external applications (e.g. web browser)", "handle_links", true)
        Spacer(Modifier.height(24.dp))
    }

    if (sortDialog) {
        ChoiceDialog(
            title = "Sorting order",
            options = listOf("name" to "Name", "popular" to "Popular", "manual" to "Manual", "last_used" to "Last used"),
            selected = sortOrder,
            onSelect = {
                sortOrder = it
                Prefs.setStr(ctx, "sources_sort", it)
                sortDialog = false
            },
            onDismiss = { sortDialog = false },
        )
    }
    if (incognitoDialog) {
        ChoiceDialog(
            title = "Incognito mode for NSFW manga",
            options = listOf("enable" to "Enable", "ask" to "Ask every time", "disable" to "Disable"),
            selected = incognito,
            onSelect = {
                incognito = it
                Prefs.setStr(ctx, "nsfw_incognito", it)
                com.mangadost.app.Nsfw.incognito = it
                incognitoDialog = false
            },
            onDismiss = { incognitoDialog = false },
        )
    }
}

private fun sortLabel(id: String): String = when (id) {
    "name" -> "Name"
    "popular" -> "Popular"
    "last_used" -> "Last used"
    else -> "Manual"
}

private fun incognitoLabel(id: String): String = when (id) {
    "enable" -> "Enable"
    "disable" -> "Disable"
    else -> "Ask every time"
}

@Composable
private fun ChoiceDialog(
    title: String,
    options: List<Pair<String, String>>,
    selected: String,
    onSelect: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    androidx.compose.material3.AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column {
                options.forEach { (id, label) ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(onClick = { onSelect(id) })
                            .padding(vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        androidx.compose.material3.RadioButton(
                            selected = selected == id,
                            onClick = { onSelect(id) },
                        )
                        Spacer(Modifier.width(12.dp))
                        Text(label, style = MaterialTheme.typography.bodyLarge)
                    }
                }
            }
        },
        confirmButton = {
            androidx.compose.material3.TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}

// ------------------------------------------------------------------ Reader settings

@Composable
fun ReaderSettingsScreen(nav: NavHostController) {
    SettingsPage("Reader settings", nav) {
        PrefChipRow(
            "Default mode", "default_mode", "standard",
            listOf("standard" to "Standard", "rtl" to "Right-to-left", "vertical" to "Vertical", "webtoon" to "Webtoon"),
        )
        PrefSwitch("Autodetect reader mode", "Automatically detect if manga is webtoon", "autodetect_mode", true)
        Divider()
        PrefChipRow(
            "Scale mode", "scale_mode", "fit_center",
            listOf("fit_center" to "Fit center", "fit_width" to "Fit width", "fit_height" to "Fit height", "fit_screen" to "Fit screen"),
        )
        PrefSwitch("Show zoom buttons", "Whether to show zoom control buttons in the bottom right corner", "zoom_buttons")
        PrefSwitch("Webtoon zoom", "Allow zoom in gesture in webtoon mode", "webtoon_zoom", true)
        PrefSwitch("Gaps in webtoon mode", "Show vertical gaps between pages in webtoon mode", "webtoon_gaps")
        PrefSwitch("Enable volume buttons", "Use volume buttons for switching pages", "volume_buttons")
        PrefSwitch("Invert navigation controls", "Swap the direction of volume button and directional key navigation", "invert_nav")
        PrefSwitch("Enable pull gesture", "Use pull gesture to switch chapters in webtoon", "pull_gesture")
        Divider()
        PrefSwitch("32-bit color mode", "Reduces banding, but may impact performance", "color32")
        PrefSwitch("Reduce memory consumption (beta)", "Reduce offscreen pages quality to use less memory", "reduce_memory")
        PrefSwitch("Crop pages", "Disabled", "crop_pages")
        Divider()
        PrefSwitch("Fullscreen mode", "Hide system status and navigation bars", "fullscreen")
        PrefChipRow(
            "Screen orientation", "screen_orientation", "default",
            listOf("default" to "Default", "portrait" to "Portrait", "landscape" to "Landscape"),
        )
        PrefSwitch("Keep screen on", "Do not turn the screen off while you're reading manga", "keep_screen_on", true)
        PrefSwitch("Show information bar in reader", "Show the current time and reading progress at the top", "info_bar", true)
        PrefSwitch("Transparent reader information bar", "", "transparent_info_bar", true)
        PrefSwitch("Show chapter change popup", "Show a pop-up message with a chapter title when it is changed", "chapter_popup", true)
        PrefSwitch("Numbered pages", "Show page numbers in bottom corner", "numbered_pages")
        PrefSwitch("Preload pages", "Only on Wi-Fi", "preload_pages", true)
        Spacer(Modifier.height(24.dp))
    }
}

// ------------------------------------------------------------------ Storage and network

private data class StorageInfo(val savedManga: Long, val pagesCache: Long, val otherCache: Long, val available: Long)

private fun dirSize(dir: File?): Long {
    if (dir == null || !dir.exists()) return 0L
    var total = 0L
    try {
        dir.walkTopDown().forEach { if (it.isFile) total += it.length() }
    } catch (e: Exception) {
        return total
    }
    return total
}

private fun formatBytes(bytes: Long): String {
    val kb = 1024.0
    return when {
        bytes >= kb * kb * kb -> String.format("%.1f GB", bytes / (kb * kb * kb))
        bytes >= kb * kb -> String.format("%.1f MB", bytes / (kb * kb))
        bytes >= kb -> String.format("%.0f KB", bytes / kb)
        else -> "$bytes B"
    }
}

private fun computeStorage(ctx: Context): StorageInfo {
    val downloads = File(ctx.filesDir, "downloads")
    val cache = ctx.cacheDir
    val imgCache = File(cache, "image_cache")
    val pages = dirSize(imgCache)
    val other = (dirSize(cache) - pages).coerceAtLeast(0L)
    val available = try {
        StatFs(ctx.filesDir.absolutePath).availableBytes
    } catch (e: Exception) {
        0L
    }
    return StorageInfo(dirSize(downloads), pages, other, available)
}

@Composable
fun StorageNetworkSettingsScreen(nav: NavHostController) {
    val ctx = LocalContext.current
    val info = remember { computeStorage(ctx) }
    val total = (info.savedManga + info.pagesCache + info.otherCache + info.available).coerceAtLeast(1L)
    val savedFrac = (info.savedManga.toFloat() / total).coerceIn(0.0001f, 1f)
    val pagesFrac = (info.pagesCache.toFloat() / total).coerceIn(0.0001f, 1f)
    val otherFrac = (info.otherCache.toFloat() / total).coerceIn(0.0001f, 1f)

    SettingsPage("Storage and network", nav) {
        Text("Storage usage", Modifier.padding(vertical = 8.dp), style = MaterialTheme.typography.bodyLarge)
        Row(
            modifier = Modifier.fillMaxWidth().height(12.dp),
            horizontalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Box(Modifier.weight(savedFrac).fillMaxSize().background(Color(0xFF6C63FF)))
            Box(Modifier.weight(pagesFrac).fillMaxSize().background(Color(0xFFE07A5F)))
            Box(Modifier.weight(otherFrac).fillMaxSize().background(Color(0xFFA3C45C)))
            Box(Modifier.weight((1f - savedFrac - pagesFrac - otherFrac).coerceAtLeast(0.0001f)).fillMaxSize().background(Color(0xFF6B5E55)))
        }
        Spacer(Modifier.height(10.dp))
        LegendRow(Color(0xFF6C63FF), "${formatBytes(info.savedManga)} - Saved manga")
        LegendRow(Color(0xFFE07A5F), "${formatBytes(info.pagesCache)} - Pages cache")
        LegendRow(Color(0xFFA3C45C), "${formatBytes(info.otherCache)} - Other cache")
        LegendRow(Color(0xFF6B5E55), "${formatBytes(info.available)} - Available")
        Divider()
        ValueRow("Data removal", "Clear image cache from Debug")
        PrefChipRow(
            "Content preloading", "preload", "never",
            listOf("never" to "Never", "wifi" to "Only on Wi-Fi", "always" to "Always"),
        )
        PrefChipRow(
            "Preload pages", "preload_pages_mode", "wifi",
            listOf("never" to "Never", "wifi" to "Only on Wi-Fi", "always" to "Always"),
        )
        Divider()
        ValueRow("Proxy", "Disabled")
        ValueRow("DNS over HTTPS", "Disabled")
        ValueRow("Images optimization proxy", "None")
        PrefSwitch("Ignore SSL errors", "Disable SSL certificate verification if you face SSL issues. Application restart is required.", "ignore_ssl")
        PrefSwitch("Disable connectivity check", "Skip the connectivity check in case you have issues with it", "disable_conn_check")
        PrefSwitch("Block ads in browser", "Block advertisement in the built-in browser (beta)", "block_ads")
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun LegendRow(color: Color, text: String) {
    Row(Modifier.padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(10.dp).background(color, CircleShape))
        Spacer(Modifier.width(10.dp))
        Text(text, style = MaterialTheme.typography.bodySmall)
    }
}

// ------------------------------------------------------------------ Downloads

@Composable
fun DownloadSettingsScreen(nav: NavHostController) {
    SettingsPage("Downloads", nav) {
        ValueRow("Local manga directories", "${LocalBooksCount()} items")
        ValueRow("Downloads folder", "Internal app storage")
        PrefChipRow(
            "Preferred download format", "download_format", "auto",
            listOf("auto" to "Automatic", "jpg" to "JPG", "png" to "PNG"),
        )
        PrefChipRow(
            "Downloading over cellular network", "cellular_download", "ask",
            listOf("ask" to "Ask every time", "allow" to "Allow", "wifi" to "Wi-Fi only"),
        )
        Text(
            text = "You can enable download slowdown for each manga source individually if you are having problems with server-side blocking.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(vertical = 8.dp),
        )
        Divider()
        PrefSwitch("Disable battery optimization", "Might help with getting the download started if you have issues with it", "battery_opt")
        Divider()
        ValueRow("Default page save directory", "Not set")
        PrefSwitch("Ask for the destination dir every time", "", "ask_dest_dir", true)
        Spacer(Modifier.height(24.dp))
    }
}

private fun LocalBooksCount(): Int = com.mangadost.app.LocalBooks.books.size

// ------------------------------------------------------------------ Check for new chapters

@Composable
fun UpdatesSettingsScreen(nav: NavHostController) {
    SettingsPage("Check for new chapters", nav) {
        ValueRow("Look for updates", "Open the new-chapters feed", onClick = { nav.navigate("updates") })
        PrefSwitch("Notifications settings", "Notify when new chapters of your library manga appear", "update_notifications")
        PrefSwitch("Check on app start", "Look for new chapters when MangaDost opens", "check_updates", true)
        Spacer(Modifier.height(24.dp))
    }
}

// ------------------------------------------------------------------ Services

@Composable
fun ServicesSettingsScreen(nav: NavHostController) {
    SettingsPage("Services", nav) {
        PrefSwitch("Suggestions", "Show manga suggestions on the details screen", "suggestions", true)
        PrefSwitch("Synchronization", "Sync reading progress across devices (not configured)", "sync")
        PrefSwitch("Tracking", "Send reading progress to trackers (not configured)", "tracking")
        Spacer(Modifier.height(24.dp))
    }
}

// ------------------------------------------------------------------ Backup and restore

@Composable
fun BackupSettingsScreen(nav: NavHostController) {
    val ctx = LocalContext.current
    var message by remember { mutableStateOf("") }
    SettingsPage("Backup and restore", nav) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp),
        ) {
            Text("Create a backup", style = MaterialTheme.typography.bodyLarge)
            Text("Library and bookmarks are saved to a JSON file in app storage", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(8.dp))
            androidx.compose.material3.TextButton(onClick = { message = Backup.create(ctx) }) { Text("Create backup") }
            androidx.compose.material3.TextButton(onClick = { message = Backup.restore(ctx) }) { Text("Restore backup") }
            if (message.isNotBlank()) {
                Text(message, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
            }
        }
        PrefSwitch("Periodic backups", "Save a backup every time the app starts", "periodic_backup")
        Spacer(Modifier.height(24.dp))
    }
}

// ------------------------------------------------------------------ About

@Composable
fun AboutSettingsScreen(nav: NavHostController) {
    SettingsPage("About", nav) {
        Text("MangaDost", style = MaterialTheme.typography.headlineSmall, modifier = Modifier.padding(top = 12.dp))
        Text("Version 2.10", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(12.dp))
        Text(
            "A clean, ad-free manga reader. Sources: MangaDex, Atsu, Omega and the kotatsu-parsers source catalogue.",
            style = MaterialTheme.typography.bodyMedium,
        )
        Divider()
        ValueRow("Libraries", "kotatsu-parsers, jsoup, OkHttp, Coil, Jetpack Compose")
        Spacer(Modifier.height(24.dp))
    }
}

// ------------------------------------------------------------------ Debug

@Composable
fun DebugSettingsScreen(nav: NavHostController) {
    val ctx = LocalContext.current
    var message by remember { mutableStateOf("") }
    SettingsPage("Debug", nav) {
        ValueRow("Sources available", "${KotatsuSources.all().size}")
        ValueRow("Pinned sources", "${KotatsuSources.pinned.size}")
        ValueRow("Library items", "${Library.items.size}")
        ValueRow("History items", "${History.items.size}")
        ValueRow("Bookmarks", "${Bookmarks.items.size}")
        ValueRow("Downloads", "${Downloads.items.size}")
        Spacer(Modifier.height(8.dp))
        androidx.compose.material3.TextButton(onClick = {
            val dir = File(ctx.cacheDir, "image_cache")
            val ok = dir.deleteRecursively()
            message = if (ok) "Image cache cleared" else "Nothing to clear"
        }) { Text("Clear image cache") }
        if (message.isNotBlank()) {
            Text(message, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
        }
        Spacer(Modifier.height(24.dp))
    }
}
