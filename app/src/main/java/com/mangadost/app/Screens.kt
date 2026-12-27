package com.mangadost.app

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController
import coil.compose.AsyncImage
import kotlinx.coroutines.launch

fun chapterLabel(c: Chapter): String {
    val num = if (c.chapter.isNotBlank() && c.chapter != "0") "Ch. ${c.chapter}" else ""
    val label = listOf(num, c.title).filter { it.isNotBlank() }.joinToString(" - ")
    return label.ifBlank { "Chapter ${c.id.take(6)}" }
}

@Composable
fun SearchBar(nav: NavHostController) {
    Surface(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp).clickable { nav.navigate("search") },
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
    ) {
        Row(Modifier.padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("Search manga", style = MaterialTheme.typography.bodyLarge)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SourceChips(source: String, onSelect: (String) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        FilterChip(
            selected = source == Sources.ALL,
            onClick = { onSelect(Sources.ALL) },
            label = { Text("All sources") },
        )
        Sources.labels.forEach { (id, label) ->
            FilterChip(
                selected = source == id,
                onClick = { onSelect(id) },
                label = { Text(label) },
            )
        }
    }
}

@Composable
fun EmptyState(title: String, subtitle: String) {
    Column(
        modifier = Modifier.fillMaxSize().padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(title, style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(8.dp))
        Text(subtitle, style = MaterialTheme.typography.bodyMedium)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HistoryScreen(nav: NavHostController) {
    val ctx = LocalContext.current
    var filter by remember { mutableStateOf("") }
    val entries = History.items.filter { e ->
        when (filter) {
            "device" -> Downloads.isDownloaded(e.chapterId)
            "completed" -> e.manga.status == "completed"
            else -> true
        }
    }
    Scaffold(
        topBar = { SearchBar(nav) },
        bottomBar = { BottomBar(nav, "history") },
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                FilterChip(
                    selected = filter == "device",
                    onClick = { filter = if (filter == "device") "" else "device" },
                    label = { Text("On device") },
                )
                FilterChip(
                    selected = filter == "completed",
                    onClick = { filter = if (filter == "completed") "" else "completed" },
                    label = { Text("Completed") },
                )
            }
            if (entries.isEmpty()) {
                EmptyState("It's kind of empty here...", "Jo manga padhoge wo yahan dikhegi")
            } else {
                LazyColumn(Modifier.fillMaxSize()) {
                    items(entries, key = { it.manga.source + it.manga.id }) { e ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { nav.navigate("reader/${e.manga.source}/${e.manga.id}/${e.chapterId}?page=${e.page}") }
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            AsyncImage(
                                model = e.manga.coverUrl,
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.width(56.dp).height(80.dp),
                            )
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text(e.manga.title, maxLines = 2, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.titleSmall)
                                Text("${e.chapterLabel} · ${History.percent(e)}%", style = MaterialTheme.typography.bodySmall)
                            }
                            Text("${History.percent(e)}%", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FavouritesScreen(nav: NavHostController) {
    var tab by remember { mutableStateOf("all") }
    val list = if (tab == "later") Library.items.filter { ReadLater.has(it.source, it.id) } else Library.items
    Scaffold(
        topBar = { SearchBar(nav) },
        bottomBar = { BottomBar(nav, "favourites") },
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                TextButton(onClick = { tab = "all" }) { Text("All favourites") }
                TextButton(onClick = { tab = "later" }) { Text("Read later") }
            }
            if (list.isEmpty()) {
                EmptyState(
                    "It's kind of empty here...",
                    if (tab == "later") "No read later manga yet" else "No favourites yet",
                )
            } else {
                MangaList(list, nav)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExploreScreen(nav: NavHostController) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    Scaffold(
        topBar = { SearchBar(nav) },
        bottomBar = { BottomBar(nav, "explore") },
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).padding(horizontal = 12.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = { nav.navigate("local") }, modifier = Modifier.weight(1f)) { Text("Local storage") }
                OutlinedButton(onClick = { nav.navigate("bookmarks") }, modifier = Modifier.weight(1f)) { Text("Bookmarks") }
            }
            Spacer(Modifier.height(8.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = {
                        scope.launch {
                            val list = try {
                                MangaApi.browse(Prefs.source(ctx), "popular")
                            } catch (e: Exception) {
                                emptyList()
                            }
                            if (list.isNotEmpty()) {
                                val m = list.random()
                                nav.navigate("detail/${m.source}/${m.id}")
                            }
                        }
                    },
                    modifier = Modifier.weight(1f),
                ) { Text("Random") }
                OutlinedButton(onClick = { nav.navigate("downloads") }, modifier = Modifier.weight(1f)) { Text("Downloads") }
            }
            Spacer(Modifier.height(16.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Manga sources", style = MaterialTheme.typography.titleMedium)
                TextButton(onClick = { nav.navigate("catalog/${Sources.ALL}") }) { Text("Catalog") }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Sources.labels.forEach { (id, label) ->
                    Column(
                        modifier = Modifier.clickable { nav.navigate("catalog/$id") }.padding(4.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(72.dp)
                                .background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(16.dp)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(label.take(1), style = MaterialTheme.typography.headlineSmall)
                        }
                        Spacer(Modifier.height(4.dp))
                        Text(label, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FeedScreen(nav: NavHostController) {
    val key = "feed-" + Library.items.joinToString(",") { it.source + ":" + it.id } + "-" + History.items.size
    val res = rememberApi(key) { computeFeed() }
    Scaffold(
        topBar = { SearchBar(nav) },
        bottomBar = { BottomBar(nav, "feed") },
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) {
            if (res.loading) LoadingBox()
            else if (res.error != null) Text("Error: ${res.error}", Modifier.align(Alignment.Center).padding(24.dp))
            else {
                val list = res.data ?: emptyList()
                if (list.isEmpty()) {
                    EmptyState("It's kind of empty here...", "New chapters of what you are reading are shown here")
                } else {
                    LazyColumn(Modifier.fillMaxSize()) {
                        items(list, key = { it.manga.source + it.manga.id }) { f ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { nav.navigate("reader/${f.manga.source}/${f.manga.id}/${f.newChapters.first().id}") }
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                AsyncImage(
                                    model = f.manga.coverUrl,
                                    contentDescription = null,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.width(56.dp).height(80.dp),
                                )
                                Spacer(Modifier.width(12.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(f.manga.title, maxLines = 2, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.titleSmall)
                                    Text("${f.newChapters.size} new chapters", style = MaterialTheme.typography.bodySmall)
                                    Text(chapterLabel(f.newChapters.last()), style = MaterialTheme.typography.bodySmall)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CatalogScreen(nav: NavHostController, source: String) {
    val ctx = LocalContext.current
    var sort by remember { mutableStateOf("popular") }
    val res = rememberApi("browse-$source-$sort") { MangaApi.browse(source, sort) }
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Catalog") },
                navigationIcon = { TextButton(onClick = { nav.popBackStack() }) { Text("Back") } },
            )
        },
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            SourceChips(source) { picked ->
                Prefs.setSource(ctx, picked)
                nav.navigate("catalog/$picked") {
                    popUpTo("catalog/$source") { inclusive = true }
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                listOf("popular" to "Popular", "latest" to "Latest", "completed" to "Completed").forEach { (key, label) ->
                    FilterChip(
                        selected = sort == key,
                        onClick = { sort = key },
                        label = { Text(label) },
                    )
                }
            }
            Box(Modifier.fillMaxSize()) {
                if (res.loading) LoadingBox()
                else if (res.error != null) Text("Error: ${res.error}", Modifier.align(Alignment.Center).padding(24.dp))
                else MangaList(res.data ?: emptyList(), nav)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SearchScreen(nav: NavHostController, initialQuery: String) {
    val ctx = LocalContext.current
    var source by remember { mutableStateOf(Prefs.source(ctx)) }
    var query by remember { mutableStateOf(initialQuery) }
    var submitted by remember { mutableStateOf(initialQuery) }
    val res = rememberApi("$source-$submitted") {
        if (submitted.isBlank()) emptyList() else MangaApi.search(source, submitted)
    }
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Search") },
                navigationIcon = { TextButton(onClick = { nav.popBackStack() }) { Text("Back") } },
            )
        },
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            SourceChips(source) { picked ->
                source = picked
                Prefs.setSource(ctx, picked)
            }
            Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    modifier = Modifier.weight(1f),
                    singleLine = true,
                    label = { Text("Manga ka naam") },
                )
                Spacer(Modifier.width(8.dp))
                Button(onClick = { submitted = query.trim() }) { Text("Search") }
            }
            if (res.loading) LoadingBox()
            else if (res.error != null) Text("Error: ${res.error}", Modifier.padding(24.dp))
            else {
                val list = res.data ?: emptyList()
                if (submitted.isNotBlank() && list.isEmpty()) Text("Kuch nahi mila", Modifier.padding(24.dp))
                else MangaList(list, nav)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DetailScreen(nav: NavHostController, source: String, id: String) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val mangaRes = rememberApi("manga-$source-$id") { MangaApi.manga(source, id) }
    val chapterRes = rememberApi("chapters-$source-$id") { MangaApi.chapters(source, id) }
    val ratingRes = rememberApi("rating-$source-$id") { MangaApi.rating(source, id) }
    val relatedRes = rememberApi("related-$source-$id") { MangaApi.related(source, id) }

    var saved by remember { mutableStateOf(Library.isSaved(id)) }
    var readLater by remember { mutableStateOf(ReadLater.has(source, id)) }
    var favMenu by remember { mutableStateOf(false) }
    var grid by remember { mutableStateOf(false) }

    val m = mangaRes.data
    val chapters = chapterRes.data ?: emptyList()
    val history = History.find(source, id)
    val readIndex = if (history != null) chapters.indexOfFirst { it.id == history.chapterId } else -1
    val progress = if (chapters.isNotEmpty() && readIndex >= 0) ((readIndex + 1) * 100 / chapters.size) else 0
    val nextChapter = when {
        chapters.isEmpty() -> null
        readIndex >= 0 && readIndex + 1 < chapters.size -> chapters[readIndex + 1]
        readIndex < 0 -> chapters[0]
        else -> chapters.last()
    }
    val rating = ratingRes.data
    val stars = if (rating != null) {
        val n = (rating / 2.0).coerceIn(0.0, 5.0).toInt()
        "★".repeat(n) + "☆".repeat(5 - n)
    } else {
        "—"
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(m?.title ?: "Manga", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                navigationIcon = { TextButton(onClick = { nav.popBackStack() }) { Text("←") } },
                actions = {
                    TextButton(onClick = {
                        val link = if (source == Sources.ATSU) "https://atsu.moe/title/$id" else "https://mangadex.org/title/$id"
                        val share = Intent(Intent.ACTION_SEND)
                        share.type = "text/plain"
                        share.putExtra(Intent.EXTRA_TEXT, link)
                        ctx.startActivity(Intent.createChooser(share, "Share"))
                    }) { Text("Share") }
                    TextButton(onClick = {
                        scope.launch {
                            for (c in chapters) Downloads.download(ctx, source, id, c)
                        }
                    }) { Text("⬇ All") }
                },
            )
        },
        bottomBar = {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TextButton(onClick = { grid = !grid }) { Text(if (grid) "List" else "Grid") }
                TextButton(onClick = { nav.navigate("bookmarks") }) { Text("Bookmarks") }
                Spacer(Modifier.weight(1f))
                Button(
                    onClick = { nextChapter?.let { nav.navigate("reader/$source/$id/${it.id}") } },
                    enabled = nextChapter != null,
                ) { Text("Continue") }
            }
        },
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            if (mangaRes.loading) LoadingBox()
            else if (mangaRes.error != null) Text("Error: ${mangaRes.error}", Modifier.padding(24.dp))
            else if (m != null) {
                LazyColumn(Modifier.fillMaxSize()) {
                    item {
                        Row(Modifier.padding(12.dp)) {
                            AsyncImage(
                                model = m.coverUrl,
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.width(120.dp).height(170.dp),
                            )
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text(m.title, style = MaterialTheme.typography.titleLarge, maxLines = 4, overflow = TextOverflow.Ellipsis)
                                Spacer(Modifier.height(8.dp))
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Button(onClick = {
                                        Library.toggle(ctx, m)
                                        saved = Library.isSaved(id)
                                    }) { Text(if (saved) "♥ Favourite" else "♡ Favourite this") }
                                    Box {
                                        TextButton(onClick = { favMenu = true }) { Text("▾") }
                                        DropdownMenu(expanded = favMenu, onDismissRequest = { favMenu = false }) {
                                            DropdownMenuItem(
                                                text = { Text(if (readLater) "Remove from Read later" else "Add to Read later") },
                                                onClick = {
                                                    ReadLater.toggle(ctx, source, id)
                                                    readLater = ReadLater.has(source, id)
                                                    favMenu = false
                                                },
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                    item {
                        Card(Modifier.fillMaxWidth().padding(horizontal = 12.dp)) {
                            Column(Modifier.padding(12.dp)) {
                                InfoRow("Source", Sources.label(source))
                                InfoRow("Translation", "English")
                                InfoRow("Rating", stars)
                                InfoRow(
                                    "Chapters",
                                    if (chapters.isEmpty()) "—" else "Chapter ${(readIndex + 1).coerceAtLeast(1)} of ${chapters.size}",
                                )
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text("Progress", Modifier.width(90.dp), style = MaterialTheme.typography.bodyMedium)
                                    LinearProgressIndicator(progress = { progress / 100f }, modifier = Modifier.weight(1f))
                                    Spacer(Modifier.width(8.dp))
                                    Text("$progress%", style = MaterialTheme.typography.bodySmall)
                                }
                            }
                        }
                    }
                    item {
                        Text("Description", Modifier.padding(start = 12.dp, top = 12.dp), style = MaterialTheme.typography.titleMedium)
                        Text(
                            text = m.description.ifBlank { "No description" },
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                    val related = relatedRes.data ?: emptyList()
                    if (related.isNotEmpty()) {
                        item {
                            Text("Related manga", Modifier.padding(start = 12.dp, top = 12.dp), style = MaterialTheme.typography.titleMedium)
                            LazyRow(Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
                                items(related, key = { it.id }) { r ->
                                    Column(
                                        modifier = Modifier
                                            .padding(horizontal = 6.dp)
                                            .width(100.dp)
                                            .clickable { nav.navigate("detail/${r.source}/${r.id}") },
                                    ) {
                                        AsyncImage(
                                            model = r.coverUrl,
                                            contentDescription = null,
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.width(100.dp).height(140.dp),
                                        )
                                        Text(r.title, maxLines = 2, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodySmall)
                                    }
                                }
                            }
                        }
                    }
                    item {
                        Text("Chapters", Modifier.padding(start = 12.dp, top = 12.dp, bottom = 4.dp), style = MaterialTheme.typography.titleMedium)
                    }
                    if (chapters.isEmpty()) {
                        item { Text("Koi chapter nahi mila", Modifier.padding(24.dp)) }
                    } else {
                        items(chapters, key = { it.id }) { c ->
                            val item = Downloads.state(c.id)
                            val done = item != null && item.state == "done"
                            val busy = item != null && item.state == "downloading"
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { nav.navigate("reader/$source/$id/${c.id}") }
                                    .padding(start = 16.dp, end = 4.dp, top = 2.dp, bottom = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = chapterLabel(c),
                                    modifier = Modifier.weight(1f),
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                TextButton(onClick = {
                                    if (done) {
                                        Downloads.remove(ctx, c.id)
                                    } else if (!busy) {
                                        scope.launch { Downloads.download(ctx, source, id, c) }
                                    }
                                }) {
                                    Text(
                                        when {
                                            done -> "✓ Saved"
                                            busy -> "${item!!.progress}/${item.total}"
                                            item != null && item.state == "failed" -> "Retry"
                                            else -> "⬇"
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun InfoRow(label: String, value: String) {
    Row(Modifier.padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.width(90.dp), style = MaterialTheme.typography.bodyMedium)
        Text(value, style = MaterialTheme.typography.bodyMedium)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LocalScreen(nav: NavHostController) {
    val ctx = LocalContext.current
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris: List<Uri> ->
        if (uris.isNotEmpty()) {
            val books = ArrayList<LocalBook>()
            val images = ArrayList<Uri>()
            for (u in uris) {
                val name = LocalStore.displayName(ctx, u)
                if (LocalStore.isArchive(name)) books.add(LocalBook(name, listOf(u), true)) else images.add(u)
            }
            if (images.isNotEmpty()) {
                val sorted = images.sortedBy { LocalStore.displayName(ctx, it).lowercase() }
                books.add(LocalBook("Selected images (${sorted.size})", sorted, false))
            }
            LocalBooks.books.clear()
            LocalBooks.books.addAll(books)
        }
    }
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Local files") },
                navigationIcon = { TextButton(onClick = { nav.popBackStack() }) { Text("Back") } },
            )
        },
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            Button(
                onClick = { launcher.launch(arrayOf("image/*", "application/zip", "application/x-cbz", "application/octet-stream")) },
                modifier = Modifier.padding(12.dp),
            ) {
                Text("CBZ ya images chuno")
            }
            LazyColumn {
                items(LocalBooks.books.size) { i ->
                    val b = LocalBooks.books[i]
                    Text(
                        text = b.name,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { nav.navigate("localreader/$i") }
                            .padding(16.dp),
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BookmarksScreen(nav: NavHostController) {
    val ctx = LocalContext.current
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Bookmarks") },
                navigationIcon = { TextButton(onClick = { nav.popBackStack() }) { Text("Back") } },
            )
        },
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            if (Bookmarks.items.isEmpty()) {
                Text("Abhi koi bookmark nahi", Modifier.padding(24.dp))
            } else {
                LazyColumn {
                    items(Bookmarks.items, key = { it.chapterId }) { b ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { nav.navigate("reader/${b.source}/${b.mangaId}/${b.chapterId}?page=${b.page}") }
                                .padding(horizontal = 16.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(b.label, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                Text("Page ${b.page + 1} · ${Sources.label(b.source)}", style = MaterialTheme.typography.bodySmall)
                            }
                            TextButton(onClick = { Bookmarks.removeChapter(ctx, b.chapterId) }) { Text("Hatao") }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DownloadsScreen(nav: NavHostController) {
    val ctx = LocalContext.current
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Downloads") },
                navigationIcon = { TextButton(onClick = { nav.popBackStack() }) { Text("Back") } },
            )
        },
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            if (Downloads.items.isEmpty()) {
                Text("Abhi kuch download nahi kiya. Manga kholo aur chapter ke saamne ⬇ dabao.", Modifier.padding(24.dp))
            } else {
                LazyColumn {
                    items(Downloads.items, key = { it.chapterId }) { d ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { nav.navigate("reader/${d.source}/${d.mangaId}/${d.chapterId}") }
                                .padding(horizontal = 16.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(d.title, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                Text(
                                    when (d.state) {
                                        "done" -> "Downloaded · ${d.total} pages · ${Sources.label(d.source)}"
                                        "downloading" -> "Downloading ${d.progress}/${d.total}"
                                        else -> "Failed"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                )
                            }
                            TextButton(onClick = { Downloads.remove(ctx, d.chapterId) }) { Text("Hatao") }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(nav: NavHostController) {
    val ctx = LocalContext.current
    var autoScroll by remember { mutableStateOf(Prefs.autoScroll(ctx)) }
    var twoPages by remember { mutableStateOf(Prefs.twoPages(ctx)) }
    var colorFix by remember { mutableStateOf(Prefs.colorCorrection(ctx)) }
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Settings") },
                navigationIcon = { TextButton(onClick = { nav.popBackStack() }) { Text("Back") } },
            )
        },
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Automatic scroll", Modifier.weight(1f))
                Switch(checked = autoScroll, onCheckedChange = {
                    autoScroll = it
                    Prefs.setAutoScroll(ctx, it)
                })
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Use two pages layout on landscape orientation (beta)", Modifier.weight(1f))
                Switch(checked = twoPages, onCheckedChange = {
                    twoPages = it
                    Prefs.setTwoPages(ctx, it)
                })
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Color correction", Modifier.weight(1f))
                Switch(checked = colorFix, onCheckedChange = {
                    colorFix = it
                    Prefs.setColorCorrection(ctx, it)
                })
            }
            Spacer(Modifier.height(12.dp))
            Text(
                "Read mode (Standard, Right-to-left, Vertical, Webtoon) reader ke menu se per manga save hota hai.",
                style = MaterialTheme.typography.bodySmall,
            )
        }
    }
}
