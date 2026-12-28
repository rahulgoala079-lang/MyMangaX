package com.mangadost.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController
import com.mangadost.app.KotatsuSources
import com.mangadost.app.Nsfw

private fun letterOf(title: String): String = title.trim().take(1).uppercase().ifBlank { "?" }

private fun colorOf(title: String): Color {
    val palette = listOf(
        Color(0xFF6C63FF), Color(0xFFE07A5F), Color(0xFFA3C45C), Color(0xFF3D9BE9),
        Color(0xFFC77DFF), Color(0xFFF2B134), Color(0xFF4ECDC4), Color(0xFFE63946),
    )
    return palette[Math.floorMod(title.hashCode(), palette.size)]
}

@Composable
private fun SourceAvatar(title: String, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier.size(44.dp).background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(10.dp)),
        contentAlignment = Alignment.Center,
    ) {
        Text(letterOf(title), style = MaterialTheme.typography.titleMedium, color = colorOf(title))
    }
}

private fun contentTypeLabel(name: String): String {
    val s = KotatsuSources.byName(name) ?: return ""
    val type = s.contentType.name.lowercase().replaceFirstChar { it.uppercase() }
    return "$type, ${s.locale.uppercase()}"
}

/** "Manage sources": the list of enabled (pinned) kotatsu-parsers sources. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ManageSourcesScreen(nav: NavHostController) {
    val ctx = LocalContext.current
    var searchOpen by remember { mutableStateOf(false) }
    var query by remember { mutableStateOf("") }
    var showHint by remember { mutableStateOf(true) }
    var menuFor by remember { mutableStateOf<String?>(null) }
    val pinned = KotatsuSources.pinned.toList()
    val shown = if (query.isBlank()) pinned else pinned.filter { KotatsuSources.label(it).contains(query, ignoreCase = true) }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { Text("Manage sources", style = MaterialTheme.typography.headlineSmall) },
                navigationIcon = {
                    IconButton(onClick = { nav.popBackStack() }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    IconButton(onClick = { nav.navigate("settings/sources-catalog") }) {
                        Icon(Icons.Default.Add, contentDescription = "Add source")
                    }
                    IconButton(onClick = { searchOpen = !searchOpen }) {
                        Icon(Icons.Default.Search, contentDescription = "Search")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
            )
        },
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            if (searchOpen) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
                    singleLine = true,
                    label = { Text("Search enabled sources") },
                )
            }
            if (showHint) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                ) {
                    Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("Tap and hold on an item to reorder them", style = MaterialTheme.typography.bodyMedium)
                            Text(
                                "Use the ⋮ menu to move a source up / down",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        TextButton(onClick = { showHint = false }) { Text("Got it") }
                    }
                }
            }
            if (shown.isEmpty()) {
                Text(
                    text = "No sources enabled yet. Tap + to add sources from the catalog.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(24.dp),
                )
            } else {
                LazyColumn(Modifier.fillMaxSize()) {
                    items(shown, key = { it }) { name ->
                        val title = KotatsuSources.label(name)
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            SourceAvatar(title)
                            Spacer(Modifier.width(14.dp))
                            Column(Modifier.weight(1f)) {
                                Text(title, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(
                                    contentTypeLabel(name),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Box {
                                IconButton(onClick = { menuFor = name }) {
                                    Icon(Icons.Default.MoreVert, contentDescription = "More")
                                }
                                DropdownMenu(expanded = menuFor == name, onDismissRequest = { menuFor = null }) {
                                    DropdownMenuItem(
                                        text = { Text("Move up") },
                                        onClick = {
                                            KotatsuSources.moveUp(name)
                                            KotatsuSources.persist(ctx)
                                            menuFor = null
                                        },
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Move down") },
                                        onClick = {
                                            KotatsuSources.moveDown(name)
                                            KotatsuSources.persist(ctx)
                                            menuFor = null
                                        },
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Disable") },
                                        onClick = {
                                            KotatsuSources.unpin(ctx, name)
                                            menuFor = null
                                        },
                                    )
                                }
                            }
                            IconButton(onClick = { KotatsuSources.unpin(ctx, name) }) {
                                Text("⦸", style = MaterialTheme.typography.titleLarge)
                            }
                        }
                    }
                }
            }
        }
    }
}

/** "Sources catalog": every kotatsu-parsers source with filters and a + button to enable it. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SourcesCatalogScreen(nav: NavHostController) {
    val ctx = LocalContext.current
    var query by remember { mutableStateOf("") }
    var lang by remember { mutableStateOf("en") }
    var type by remember { mutableStateOf("manga") }
    var searchOpen by remember { mutableStateOf(false) }
    var onlyNew by remember { mutableStateOf(false) }
    val nsfwOff = Nsfw.hideAdult

    val all = KotatsuSources.all().filter { s ->
        val matchesQuery = query.isBlank() || s.title.contains(query, ignoreCase = true)
        val matchesLang = lang == "all" || s.locale.startsWith(lang)
        val matchesType = when (type) {
            "comics" -> s.contentType.name.lowercase() == "comics"
            "manga" -> s.contentType.name.lowercase() != "comics"
            else -> true
        }
        val matchesNsfw = !nsfwOff || !KotatsuSources.isNsfwSource(s.name)
        matchesQuery && matchesLang && matchesType && matchesNsfw
    }
    val list = if (onlyNew) all.sortedBy { it.name } else all.sortedBy { it.title.lowercase() }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { Text("Sources catalog", style = MaterialTheme.typography.headlineSmall) },
                navigationIcon = {
                    IconButton(onClick = { nav.popBackStack() }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    IconButton(onClick = { searchOpen = !searchOpen }) {
                        Icon(Icons.Default.Search, contentDescription = "Search")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
            )
        },
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            if (searchOpen) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
                    singleLine = true,
                    label = { Text("Search sources") },
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                listOf("en" to "English", "all" to "All", "ja" to "Japanese", "ru" to "Russian").forEach { (id, label) ->
                    FilterChip(selected = lang == id, onClick = { lang = id }, label = { Text(label) })
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                FilterChip(selected = onlyNew, onClick = { onlyNew = !onlyNew }, label = { Text("New") })
                FilterChip(selected = type == "manga", onClick = { type = "manga" }, label = { Text("Manga") })
                FilterChip(selected = type == "comics", onClick = { type = "comics" }, label = { Text("Comics") })
            }
            Text(
                text = "${list.size} sources",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
            )
            LazyColumn(Modifier.fillMaxSize()) {
                items(list, key = { it.name }) { src ->
                    val pinned = KotatsuSources.isPinned(src.name)
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        SourceAvatar(src.title)
                        Spacer(Modifier.width(14.dp))
                        Column(Modifier.weight(1f)) {
                            Text(src.title, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(
                                "${src.contentType.name.lowercase().replaceFirstChar { it.uppercase() }}, ${src.locale.uppercase()}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        if (pinned) {
                            Text("✓", style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.primary)
                        } else {
                            IconButton(onClick = { KotatsuSources.pin(ctx, src.name) }) {
                                Icon(Icons.Default.Add, contentDescription = "Enable source")
                            }
                        }
                    }
                }
            }
        }
    }
}
