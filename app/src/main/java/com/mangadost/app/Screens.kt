package com.mangadost.app

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController
import coil.compose.AsyncImage

fun chapterLabel(c: Chapter): String {
    val num = if (c.chapter.isNotBlank() && c.chapter != "0") "Ch. ${c.chapter}" else ""
    val label = listOf(num, c.title).filter { it.isNotBlank() }.joinToString(" - ")
    return label.ifBlank { "Chapter ${c.id.take(6)}" }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(nav: NavHostController) {
    val res = rememberApi("popular") { MangaApi.popular() }
    Scaffold(
        topBar = { TopAppBar(title = { Text("MangaDost - Popular") }) },
        bottomBar = { BottomBar(nav, "home") },
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) {
            if (res.loading) LoadingBox()
            else if (res.error != null) Text("Error: ${res.error}", Modifier.align(Alignment.Center).padding(24.dp))
            else MangaList(res.data ?: emptyList(), nav)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SearchScreen(nav: NavHostController) {
    var query by remember { mutableStateOf("") }
    var submitted by remember { mutableStateOf("") }
    val res = rememberApi(submitted) {
        if (submitted.isBlank()) emptyList() else MangaApi.search(submitted)
    }
    Scaffold(
        topBar = { TopAppBar(title = { Text("Search") }) },
        bottomBar = { BottomBar(nav, "search") },
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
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
fun DetailScreen(nav: NavHostController, id: String) {
    val ctx = LocalContext.current
    val mangaRes = rememberApi("manga-$id") { MangaApi.manga(id) }
    val chapterRes = rememberApi("chapters-$id") { MangaApi.chapters(id) }
    val title = mangaRes.data?.title ?: "Manga"
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(title, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                navigationIcon = { TextButton(onClick = { nav.popBackStack() }) { Text("Back") } },
            )
        },
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            if (mangaRes.loading) LoadingBox()
            else if (mangaRes.error != null) Text("Error: ${mangaRes.error}", Modifier.padding(24.dp))
            else {
                val m = mangaRes.data
                if (m != null) {
                    Row(Modifier.padding(12.dp)) {
                        AsyncImage(
                            model = m.coverUrl,
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.width(110.dp).height(160.dp),
                        )
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(m.title, style = MaterialTheme.typography.titleLarge)
                            val meta = listOfNotNull(m.year?.toString(), m.status.takeIf { it.isNotBlank() })
                                .joinToString(" - ")
                            if (meta.isNotBlank()) Text(meta, style = MaterialTheme.typography.bodySmall)
                            Spacer(Modifier.height(8.dp))
                            var saved by remember(m.id) { mutableStateOf(Library.isSaved(m.id)) }
                            Button(onClick = {
                                Library.toggle(ctx, m)
                                saved = Library.isSaved(m.id)
                            }) {
                                Text(if (saved) "Library se hatao" else "Library me save karo")
                            }
                        }
                    }
                    if (m.description.isNotBlank()) {
                        Text(
                            text = m.description,
                            modifier = Modifier.padding(horizontal = 12.dp),
                            maxLines = 6,
                            overflow = TextOverflow.Ellipsis,
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = "Chapters",
                        modifier = Modifier.padding(horizontal = 12.dp),
                        style = MaterialTheme.typography.titleMedium,
                    )
                }
            }
            if (chapterRes.loading) LoadingBox()
            else if (chapterRes.error != null) Text("Chapters error: ${chapterRes.error}", Modifier.padding(24.dp))
            else {
                val chapters = chapterRes.data ?: emptyList()
                if (chapters.isEmpty()) Text("Koi chapter nahi mila", Modifier.padding(24.dp))
                LazyColumn {
                    items(chapters, key = { it.id }) { c ->
                        Text(
                            text = chapterLabel(c),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { nav.navigate("reader/$id/${c.id}") }
                                .padding(horizontal = 16.dp, vertical = 10.dp),
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LibraryScreen(nav: NavHostController) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Library") },
                actions = {
                    TextButton(onClick = { nav.navigate("bookmarks") }) { Text("Bookmarks") }
                },
            )
        },
        bottomBar = { BottomBar(nav, "library") },
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) {
            if (Library.items.isEmpty()) Text("Abhi kuch save nahi kiya", Modifier.align(Alignment.Center).padding(24.dp))
            else MangaList(Library.items, nav)
        }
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
        topBar = { TopAppBar(title = { Text("Local files") }) },
        bottomBar = { BottomBar(nav, "local") },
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
                                .clickable { nav.navigate("reader/${b.mangaId}/${b.chapterId}?page=${b.page}") }
                                .padding(horizontal = 16.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(b.label, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                Text("Page ${b.page + 1}", style = MaterialTheme.typography.bodySmall)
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
