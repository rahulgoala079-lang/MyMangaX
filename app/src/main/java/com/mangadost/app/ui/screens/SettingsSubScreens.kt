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
import com.mangadost.app.KotatsuBridge
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.List
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.DateRange
import android.content.Intent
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
import kotlinx.coroutines.launch
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
    var autoUpdate by remember { mutableStateOf(Prefs.bool(ctx, "auto_update_sources", true)) }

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
        Row(
            modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f).padding(end = 12.dp)) {
                Text("Update sources automatically", style = MaterialTheme.typography.bodyLarge)
                Text(
                    "Get repaired and new manga sources as soon as they are published, without updating the app",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Switch(
                checked = autoUpdate,
                onCheckedChange = { on ->
                    autoUpdate = on
                    Prefs.setBool(ctx, "auto_update_sources", on)
                    if (on) com.mangadost.app.ParsersUpdater.checkInBackground(ctx)
                },
            )
        }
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
    val ctx = LocalContext.current
    var enabled by remember { mutableStateOf(Prefs.bool(ctx, "check_updates", true)) }
    var frequency by remember { mutableStateOf(Prefs.str(ctx, "updates_frequency", "default")) }
    var scopeMode by remember { mutableStateOf(Prefs.str(ctx, "updates_scope", "favourites")) }
    var categories by remember { mutableStateOf(Prefs.str(ctx, "updates_categories", "favourites")) }
    var notifMode by remember { mutableStateOf(Prefs.str(ctx, "notifications_mode", "off")) }
    var autoDownload by remember { mutableStateOf(Prefs.str(ctx, "updates_auto_download", "never")) }
    var dialog by remember { mutableStateOf<String?>(null) }

    val permissionLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) notifMode = "on"
        Prefs.setStr(ctx, "notifications_mode", notifMode)
    }

    SettingsPage("Check for new chapters", nav) {
        // Highlighted card (like the screenshot)
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.primaryContainer,
            modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Check for new chapters and notify about it",
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.weight(1f).padding(end = 12.dp),
                )
                Switch(checked = enabled, onCheckedChange = {
                    enabled = it
                    Prefs.setBool(ctx, "check_updates", it)
                    com.mangadost.app.Updates.syncWorker(ctx)
                    if (it) {
                        if (android.os.Build.VERSION.SDK_INT >= 33 && !com.mangadost.app.Updates.hasPermission(ctx)) {
                            permissionLauncher.launch(android.Manifest.permission.POST_NOTIFICATIONS)
                        }
                    }
                })
            }
        }
        PrefSwitch(
            "Only on Wi-Fi",
            "Do not check for new chapters using metered network connections",
            "updates_wifi_only",
            default = true,
        )
        PrefSwitch(
            "Auto-download new chapters",
            "Automatically download newly detected chapters of library manga",
            "auto_download_new",
        )
        PrefSwitch(
            "Delete after reading",
            "Delete downloaded chapter files once you reach the last page",
            "delete_after_reading",
        )
        ValueRow("Frequency of check", frequencyLabel(frequency), onClick = { dialog = "frequency" })
        Divider()
        ValueRow("Look for updates", scopeLabel(scopeMode), onClick = { dialog = "scope" })
        ValueRow("Favourite categories", categoriesLabel(categories), onClick = { dialog = "categories" })
        ValueRow("Notifications settings", notifLabel(notifMode), onClick = { dialog = "notif" })
        PrefSwitch(
            "Disable NSFW notifications",
            "Do not show notifications about NSFW manga updates",
            "nsfw_notif_disable",
        )
        ValueRow("Download new chapters", autoDownloadLabel(autoDownload), onClick = { dialog = "download" })
        Divider()
        Text(
            text = "Debug",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(top = 8.dp, bottom = 4.dp),
        )
        ValueRow(
            "Checking for new chapters log",
            "Debug information about background checks for new chapters",
            onClick = { nav.navigate("settings/updates-log") },
        )
        Spacer(Modifier.height(24.dp))
    }

    when (dialog) {
        "frequency" -> ChoiceDialog(
            title = "Frequency of check",
            options = listOf(
                "default" to "Default",
                "15m" to "15 minutes",
                "1h" to "1 hour",
                "6h" to "6 hours",
                "daily" to "Daily",
            ),
            selected = frequency,
            onSelect = { frequency = it; Prefs.setStr(ctx, "updates_frequency", it); dialog = null },
            onDismiss = { dialog = null },
        )
        "scope" -> ChoiceDialog(
            title = "Look for updates",
            options = listOf("favourites" to "Favourites", "favourites_read_later" to "Favourites and read later"),
            selected = scopeMode,
            onSelect = { scopeMode = it; Prefs.setStr(ctx, "updates_scope", it); dialog = null },
            onDismiss = { dialog = null },
        )
        "categories" -> ChoiceDialog(
            title = "Favourite categories",
            options = listOf("favourites" to "Favourites (1 of 1 on)", "all" to "All"),
            selected = categories,
            onSelect = { categories = it; Prefs.setStr(ctx, "updates_categories", it); dialog = null },
            onDismiss = { dialog = null },
        )
        "notif" -> ChoiceDialog(
            title = "Notifications settings",
            options = listOf("on" to "Notifications enabled", "off" to "Disabled — highlight new chapters in lists"),
            selected = notifMode,
            onSelect = {
                notifMode = it
                Prefs.setStr(ctx, "notifications_mode", it)
                dialog = null
                if (it == "on" && android.os.Build.VERSION.SDK_INT >= 33 && !com.mangadost.app.Updates.hasPermission(ctx)) {
                    permissionLauncher.launch(android.Manifest.permission.POST_NOTIFICATIONS)
                }
            },
            onDismiss = { dialog = null },
        )
        "download" -> ChoiceDialog(
            title = "Download new chapters",
            options = listOf("never" to "Never", "wifi" to "Wi-Fi only", "always" to "Always"),
            selected = autoDownload,
            onSelect = { autoDownload = it; Prefs.setStr(ctx, "updates_auto_download", it); dialog = null },
            onDismiss = { dialog = null },
        )
    }
}

private fun frequencyLabel(id: String): String = when (id) {
    "15m" -> "15 minutes"
    "1h" -> "1 hour"
    "6h" -> "6 hours"
    "daily" -> "Daily"
    else -> "Default"
}

private fun scopeLabel(id: String): String = when (id) {
    "favourites_read_later" -> "Favourites and read later"
    else -> "Favourites"
}

private fun categoriesLabel(id: String): String = if (id == "all") "1 of 1 on" else "1 of 1 on"

private fun notifLabel(id: String): String = if (id == "on") {
    "Notifications enabled"
} else {
    "You will not receive notifications but new chapters will be highlighted in the lists"
}

private fun autoDownloadLabel(id: String): String = when (id) {
    "wifi" -> "Wi-Fi only"
    "always" -> "Always"
    else -> "Never"
}

// ------------------------------------------------------------------ Check for new chapters log

@Composable
fun UpdatesLogScreen(nav: NavHostController) {
    val ctx = LocalContext.current
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    var result by remember { mutableStateOf(com.mangadost.app.Updates.lastCheck(ctx)) }
    var busy by remember { mutableStateOf(false) }
    var permissionMsg by remember { mutableStateOf("") }

    SettingsPage("Checking for new chapters log", nav) {
        Text(
            text = "Last check: ${com.mangadost.app.Updates.formatTime(result.at)}",
            style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier.padding(top = 12.dp),
        )
        Text(
            text = "New chapters found: ${result.newChapters} (${result.mangas} manga)",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (result.summary.isNotBlank()) {
            Text(
                text = result.summary,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 6.dp),
            )
        }
        Spacer(Modifier.height(12.dp))
        androidx.compose.material3.Button(
            onClick = {
                busy = true
                scope.launch {
                    try {
                        result = com.mangadost.app.Updates.checkNow(ctx)
                        permissionMsg = if (!com.mangadost.app.Updates.hasPermission(ctx)) {
                            "Notification permission is not granted — new chapters will only be highlighted in the Updates list."
                        } else {
                            ""
                        }
                    } catch (e: Exception) {
                        permissionMsg = "Check failed: ${e.message}"
                    } finally {
                        busy = false
                    }
                }
            },
            enabled = !busy,
        ) { Text(if (busy) "Checking…" else "Check now") }
        if (permissionMsg.isNotBlank()) {
            Text(
                text = permissionMsg,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(top = 8.dp),
            )
        }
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
    val ctx = LocalContext.current
    val versionName = remember {
        try {
            ctx.packageManager.getPackageInfo(ctx.packageName, 0).versionName ?: "3.0.2"
        } catch (e: Exception) {
            "3.0.2"
        }
    }
    var unstable by remember { mutableStateOf(Prefs.bool(ctx, "unstable_updates", false)) }
    var updatedAt by remember { mutableStateOf(Prefs.str(ctx, "sources_updated_at", "")) }
    var message by remember { mutableStateOf("") }
    var showChangelog by remember { mutableStateOf(false) }

    val openUrl: (String) -> Unit = { url ->
        try {
            ctx.startActivity(Intent(Intent.ACTION_VIEW, android.net.Uri.parse(url)))
        } catch (e: Exception) {
            message = "No browser available"
        }
    }

    SettingsPage("About", nav) {
        AboutRow(
            icon = Icons.Default.Info,
            title = "Version $versionName",
            subtitle = "Check for updates",
            onClick = { openUrl("https://github.com/rahulgoala079-lang/MyMangaX/releases") },
        )
        Row(
            modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                Icons.Default.Refresh,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.width(40.dp),
            )
            Column(Modifier.weight(1f).padding(end = 12.dp)) {
                Text("Allow unstable updates", style = MaterialTheme.typography.bodyLarge)
                Text(
                    "Receive notifications about unstable builds",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Switch(checked = unstable, onCheckedChange = {
                unstable = it
                Prefs.setBool(ctx, "unstable_updates", it)
            })
        }
        AboutRow(
            icon = Icons.Default.List,
            title = "Manga sources",
            subtitle = sourcesVersionLabel(updatedAt),
            onClick = {
                KotatsuBridge.refresh(ctx)
                val now = System.currentTimeMillis().toString()
                Prefs.setStr(ctx, "sources_updated_at", now)
                updatedAt = now
                message = "Manga sources updated — ${KotatsuSources.all().size} sources, ${KotatsuSources.pinned.size} on"
            },
        )
        AboutRow(
            icon = Icons.Default.DateRange,
            title = "Changelog",
            subtitle = "Changes history for recently released versions",
            onClick = { showChangelog = true },
        )
        Divider()
        AboutRow(
            icon = Icons.Default.Home,
            title = "User manual",
            subtitle = "https://github.com/rahulgoala079-lang/MyMangaX#readme",
            onClick = { openUrl("https://github.com/rahulgoala079-lang/MyMangaX#readme") },
        )
        AboutRow(
            icon = Icons.Default.List,
            title = "Source code",
            subtitle = "https://github.com/rahulgoala079-lang/MyMangaX",
            onClick = { openUrl("https://github.com/rahulgoala079-lang/MyMangaX") },
        )
        AboutRow(
            icon = Icons.Default.List,
            title = "Parser source code",
            subtitle = "https://github.com/Kotatsu-Redo/kotatsu-parsers-redo",
            onClick = { openUrl("https://github.com/Kotatsu-Redo/kotatsu-parsers-redo") },
        )
        AboutRow(
            icon = Icons.Default.Email,
            title = "Report an issue",
            subtitle = "https://github.com/rahulgoala079-lang/MyMangaX/issues",
            onClick = { openUrl("https://github.com/rahulgoala079-lang/MyMangaX/issues") },
        )
        AboutRow(
            icon = Icons.Default.Favorite,
            title = "Support MangaDost",
            subtitle = "Star the project on GitHub",
            onClick = { openUrl("https://github.com/rahulgoala079-lang/MyMangaX") },
        )
        if (message.isNotBlank()) {
            Text(
                text = message,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(top = 10.dp),
            )
        }
        Spacer(Modifier.height(24.dp))
    }

    if (showChangelog) {
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { showChangelog = false },
            title = { Text("Changelog") },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    Text(
                        text = CHANGELOG_TEXT,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            },
            confirmButton = {
                androidx.compose.material3.TextButton(onClick = { showChangelog = false }) { Text("Close") }
            },
        )
    }
}

/** "kotatsu-parsers df7873874d (26 Dec 2026), updated 28 Dec 2026" style subtitle. */
private fun sourcesVersionLabel(updatedAtMillis: String): String {
    val revision = KotatsuBridge.parsersRevision().ifBlank { "unknown" }.take(10)
    val seconds = KotatsuBridge.parsersVersionSeconds()
    val datePart = if (seconds > 0) {
        val d = java.text.SimpleDateFormat("dd MMM yyyy", java.util.Locale.US)
            .format(java.util.Date(seconds * 1000L))
        " ($d)"
    } else {
        ""
    }
    val base = "kotatsu-parsers-redo $revision$datePart"
    val at = updatedAtMillis.toLongOrNull() ?: return "$base, updated since the app was installed"
    val fmt = java.text.SimpleDateFormat("dd MMM yyyy", java.util.Locale.US).format(java.util.Date(at))
    return "$base, updated $fmt"
}

@Composable
private fun AboutRow(icon: androidx.compose.ui.graphics.vector.ImageVector, title: String, subtitle: String, onClick: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.width(40.dp),
        )
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            if (subtitle.isNotBlank()) {
                Text(
                    subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

private const val CHANGELOG_TEXT = """v3.0.2 — About screen with clickable version / sources / changelog links; Manga sources updates on tap.
v3.0.1 — Captcha dialog on Explore, Search and Details; the source URL is taken from the error and retried after solving.
v3.0.0 — Explore infinite scrolling, Details bottom action bar (chapters, grid, bookmark, Read/Incognito), captcha WebView solver.
v2.3.9 — Kotatsu-style lazy page resolution for kotatsu-parsers sources.
v2.3.8 — Page URLs resolve 16 at a time, direct image URL shortcut, 5-minute page cache.
v2.3.7 — One getDetails per chapter (single-flight) for kotatsu-parsers.
v2.3.6 — Chapter pages of kotatsu-parsers sources resolve in parallel.
v2.3.5 — MangaDex CDN app User-Agent (covers), Atsu chapter list de-duplicated by chapter id.
v2.3.4 — System DNS first with fast DoH fallback, absolute publicUrl, details cache.
v2.3.3 — MangaDex API app User-Agent + HTML retry, Atsu details cover, Omega chapter fallback.
v2.3.2 — One shared OkHttpClient (DoH, timeouts, cookies, UA + Referer), MangaDex HTML block guard, WebView verify screen.
v2.3.1 — 30s timeouts, WebView cookie sync, Madara AJAX chapter fallback.
v2.3.0 — Chapter URL as Referer for HTML sources, shared cookie jar, Google DoH, Jsoup page fallback.
v2.2.9 — All-source audit: MangaDex language fallback, Atsu chapter numbers, cover preservation on details.
v2.2.7 — kotatsu-parsers cover URL normalisation (cdn.atsu.moe).
v2.2.5 — Atsu cdn.atsu.moe rewrite, MangaDex cover URL fix, DoH fallback.
v2.2.1 — Atsu image fix (Referer/Origin, getPageUrl fallback), reader Retry UI.
v2.2.0 — AVIF decoder (AOM), MangaDex covers.
v2.0.0 — Dark charcoal & crimson theme, adaptive icon, screens split into files.
v1.0.0 — First MangaDost build: MangaDex, Atsu, Omega sources, reader, library, downloads."""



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
