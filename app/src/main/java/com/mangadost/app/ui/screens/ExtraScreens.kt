package com.mangadost.app.ui.screens

import com.mangadost.app.routeArg
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.List
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController
import com.mangadost.app.Bookmarks
import com.mangadost.app.Downloads
import com.mangadost.app.LocalBook
import com.mangadost.app.LocalBooks
import com.mangadost.app.LocalStore
import com.mangadost.app.Sources
import com.mangadost.app.ui.components.EmptyState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SubScreenTopBar(title: String, nav: NavHostController) {
    TopAppBar(
        title = { Text(title) },
        navigationIcon = {
            IconButton(onClick = { nav.popBackStack() }) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
            }
        },
        colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
    )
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
        containerColor = MaterialTheme.colorScheme.background,
        topBar = { SubScreenTopBar("Local files", nav) },
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            Button(
                onClick = {
                    launcher.launch(arrayOf("image/*", "application/zip", "application/x-cbz", "application/octet-stream"))
                },
                modifier = Modifier.padding(16.dp),
            ) {
                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Choose CBZ or images")
            }
            if (LocalBooks.books.isEmpty()) {
                EmptyState(
                    title = "No local files yet",
                    subtitle = "Pick a CBZ/ZIP archive or a set of images from your phone to read them here.",
                    icon = Icons.Default.List,
                )
            } else {
                LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 24.dp)) {
                    items(LocalBooks.books.size) { i ->
                        val book = LocalBooks.books[i]
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { nav.navigate("localreader/$i") }
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(MaterialTheme.colorScheme.surfaceVariant),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    Icons.Default.List,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text(
                                    text = book.name,
                                    style = MaterialTheme.typography.bodyLarge,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = if (book.archive) "Archive" else "${book.uris.size} images",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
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
fun BookmarksScreen(nav: NavHostController) {
    val ctx = LocalContext.current
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = { SubScreenTopBar("Bookmarks", nav) },
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) {
            if (Bookmarks.items.isEmpty()) {
                EmptyState(
                    title = "No bookmarks yet",
                    subtitle = "Open a chapter and choose “Add bookmark” from the reader menu to save your place.",
                    icon = Icons.Default.Star,
                )
            } else {
                LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 24.dp)) {
                    items(Bookmarks.items, key = { it.chapterId }) { b ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    nav.navigate("reader/${b.source}/${routeArg(b.mangaId)}/${routeArg(b.chapterId)}?page=${b.page}")
                                }
                                .padding(start = 16.dp, end = 4.dp, top = 10.dp, bottom = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(b.label, maxLines = 2, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodyLarge)
                                Text(
                                    text = "Page ${b.page + 1} · ${Sources.label(b.source)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            TextButton(onClick = { Bookmarks.removeChapter(ctx, b.chapterId) }) { Text("Remove") }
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
        containerColor = MaterialTheme.colorScheme.background,
        topBar = { SubScreenTopBar("Downloads", nav) },
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) {
            if (Downloads.items.isEmpty()) {
                EmptyState(
                    title = "No downloads yet",
                    subtitle = "Open a manga and tap the download icon next to a chapter to save it for offline reading.",
                    icon = Icons.Default.KeyboardArrowDown,
                )
            } else {
                LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 24.dp)) {
                    items(Downloads.items, key = { it.chapterId }) { d ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { nav.navigate("reader/${d.source}/${routeArg(d.mangaId)}/${routeArg(d.chapterId)}") }
                                .padding(start = 16.dp, end = 4.dp, top = 10.dp, bottom = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(d.title, maxLines = 2, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodyLarge)
                                Text(
                                    text = when (d.state) {
                                        "done" -> "Downloaded · ${d.total} pages · ${Sources.label(d.source)}"
                                        "downloading" -> "Downloading ${d.progress}/${d.total}"
                                        else -> "Failed"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            TextButton(onClick = { Downloads.remove(ctx, d.chapterId) }) { Text("Remove") }
                        }
                    }
                }
            }
        }
    }
}
