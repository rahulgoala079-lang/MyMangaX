package com.mangadost.app.ui.screens

import com.mangadost.app.routeArg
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController
import com.mangadost.app.History
import com.mangadost.app.Library
import com.mangadost.app.ReadLater
import com.mangadost.app.chapterLabel
import com.mangadost.app.computeFeed
import com.mangadost.app.rememberApi
import com.mangadost.app.ui.components.CoverThumb
import com.mangadost.app.ui.components.EmptyState
import com.mangadost.app.ui.components.ErrorState
import com.mangadost.app.ui.components.MangaDostBottomBar
import com.mangadost.app.ui.components.MangaGrid
import com.mangadost.app.ui.components.ShimmerBox

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LibraryScreen(nav: NavHostController) {
    var tab by remember { mutableStateOf("all") }
    val list = if (tab == "later") Library.items.filter { ReadLater.has(it.source, it.id) } else Library.items

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { Text("Library", style = MaterialTheme.typography.headlineSmall) },
                actions = {
                    IconButton(onClick = { nav.navigate("updates") }) {
                        Icon(Icons.Default.Notifications, contentDescription = "Updates")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
            )
        },
        bottomBar = { MangaDostBottomBar(nav, "library") },
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                FilterChip(
                    selected = tab == "all",
                    onClick = { tab = "all" },
                    label = { Text("All") },
                    shape = RoundedCornerShape(50),
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.primary,
                        selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                    ),
                )
                FilterChip(
                    selected = tab == "later",
                    onClick = { tab = "later" },
                    label = { Text("Read later") },
                    shape = RoundedCornerShape(50),
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.primary,
                        selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                    ),
                )
            }
            if (list.isEmpty()) {
                EmptyState(
                    title = if (tab == "later") "Nothing saved for later" else "Your library is empty",
                    subtitle = if (tab == "later") "Use “Add to Read later” on a manga to keep it here."
                    else "Manga you add will appear here.",
                    icon = Icons.Default.FavoriteBorder,
                )
            } else {
                MangaGrid(
                    mangas = list,
                    onOpen = { m -> nav.navigate("detail/${m.source}/${routeArg(m.id)}") },
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UpdatesScreen(nav: NavHostController) {
    var attempt by remember { mutableStateOf(0) }
    val key = "feed-" + Library.items.joinToString(",") { it.source + ":" + it.id } + "-" + History.items.size + "-" + attempt
    val res = rememberApi(key) { computeFeed() }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { Text("Updates") },
                navigationIcon = {
                    IconButton(onClick = { nav.popBackStack() }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
            )
        },
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) {
            val error = res.error
            when {
                res.loading -> UpdateSkeleton()
                error != null -> ErrorState(error, onRetry = { attempt++ })
                else -> {
                    val list = res.data ?: emptyList()
                    if (list.isEmpty()) {
                        EmptyState(
                            title = "No new chapters",
                            subtitle = "New chapters from manga in your library will show up here.",
                            icon = Icons.Default.Notifications,
                        )
                    } else {
                        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 24.dp)) {
                            items(list, key = { it.manga.source + ":" + it.manga.id }) { item ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            nav.navigate("reader/${item.manga.source}/${routeArg(item.manga.id)}/${routeArg(item.newChapters.first().id)}")
                                        }
                                        .padding(horizontal = 16.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    CoverThumb(item.manga.coverUrl)
                                    Spacer(Modifier.width(12.dp))
                                    Column(Modifier.weight(1f)) {
                                        Text(
                                            text = item.manga.title,
                                            style = MaterialTheme.typography.titleSmall,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Text(
                                            text = "${item.newChapters.size} new chapter" + if (item.newChapters.size == 1) "" else "s",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.primary,
                                        )
                                        Text(
                                            text = chapterLabel(item.newChapters.last()),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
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
}

@Composable
private fun UpdateSkeleton() {
    Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        repeat(5) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                ShimmerBox(Modifier.width(56.dp).height(80.dp), RoundedCornerShape(8.dp))
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    ShimmerBox(Modifier.fillMaxWidth(0.7f).height(14.dp), RoundedCornerShape(6.dp))
                    ShimmerBox(Modifier.fillMaxWidth(0.45f).height(12.dp), RoundedCornerShape(6.dp))
                }
            }
        }
    }
}
