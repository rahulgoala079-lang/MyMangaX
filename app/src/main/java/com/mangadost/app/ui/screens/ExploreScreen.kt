package com.mangadost.app.ui.screens

import com.mangadost.app.routeArg
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.List
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController
import com.mangadost.app.CatalogFilter
import com.mangadost.app.Manga
import com.mangadost.app.MangaApi
import com.mangadost.app.Prefs
import com.mangadost.app.Sources
import com.mangadost.app.VerifyState
import com.mangadost.app.rememberApi
import com.mangadost.app.ui.components.EmptyState
import com.mangadost.app.ui.components.ErrorState
import com.mangadost.app.ui.components.FilterChipRow
import com.mangadost.app.ui.components.LoadingGrid
import com.mangadost.app.ui.components.MangaDostBottomBar
import com.mangadost.app.ui.components.MangaGrid
import com.mangadost.app.ui.components.SearchPill
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExploreScreen(nav: NavHostController) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var source by remember { mutableStateOf(Prefs.source(ctx)) }
    var sort by remember { mutableStateOf("popular") }
    var filter by remember { mutableStateOf(CatalogFilter.ALL) }
    var attempt by remember { mutableStateOf(0) }
    var sourceMenu by remember { mutableStateOf(false) }

    // Infinite scrolling: page 1 on every source / sort / filter change, more pages near the bottom.
    var items by remember { mutableStateOf<List<Manga>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var loadError by remember { mutableStateOf<String?>(null) }
    var page by remember { mutableIntStateOf(1) }
    var loadingMore by remember { mutableStateOf(false) }
    var endReached by remember { mutableStateOf(false) }
    var captchaDismissed by remember { mutableStateOf(false) }
    var hideAdult by remember { mutableStateOf(com.mangadost.app.Nsfw.hideAdult) }

    // Retry automatically once the captcha WebView has been closed.
    var seenVerify by remember { mutableIntStateOf(VerifyState.counter) }
    val verifyCounter = VerifyState.counter
    LaunchedEffect(verifyCounter) {
        if (verifyCounter != seenVerify) {
            seenVerify = verifyCounter
            captchaDismissed = false
            attempt++
        }
    }

    LaunchedEffect(source, sort, filter, attempt, hideAdult) {
        items = emptyList()
        page = 1
        endReached = false
        loadError = null
        loading = true
        try {
            val list = withTimeoutOrNull(60_000L) {
                withContext(Dispatchers.IO) {
                    MangaApi.browse(source, sort, genre = filter.genre, status = filter.status, page = 1)
                }
            }
            if (list == null) {
                loadError = "Timed out after 60s. Check your connection and retry."
            } else {
                items = list
                if (list.isEmpty()) endReached = true
            }
        } catch (e: Exception) {
            loadError = e.message ?: "Network error"
        }
        loading = false
    }

    val loadMore: () -> Unit = {
        if (!loadingMore && !loading && !endReached) {
            loadingMore = true
            scope.launch {
                try {
                    val next = page + 1
                    val list = withTimeoutOrNull(60_000L) {
                        withContext(Dispatchers.IO) {
                            MangaApi.browse(source, sort, genre = filter.genre, status = filter.status, page = next)
                        }
                    }
                    if (list == null || list.isEmpty()) {
                        endReached = true
                    } else {
                        val seen = items.map { it.source + ":" + it.id }.toMutableSet()
                        val fresh = list.filter { seen.add(it.source + ":" + it.id) }
                        items = items + fresh
                        page = next
                        if (fresh.isEmpty()) endReached = true
                    }
                } catch (e: Exception) {
                    endReached = true
                }
                loadingMore = false
            }
        }
    }

    // Pull-to-refresh: reload page 1 without hiding the list that is on screen.
    var refreshing by remember { mutableStateOf(false) }
    val refresh: () -> Unit = {
        if (!refreshing) {
            refreshing = true
            scope.launch {
                try {
                    val list = withTimeoutOrNull(60_000L) {
                        withContext(Dispatchers.IO) {
                            MangaApi.browse(source, sort, genre = filter.genre, status = filter.status, page = 1)
                        }
                    }
                    if (list != null) {
                        items = list
                        page = 1
                        endReached = list.isEmpty()
                        loadError = null
                    }
                } catch (e: Exception) {
                    // keep what is on screen
                }
                refreshing = false
            }
        }
    }

    val sourceOptions = listOf(Sources.ALL to "All sources") + Sources.labels

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            Column(Modifier.fillMaxWidth()) {
                TopAppBar(
                    title = { Text("Explore", style = MaterialTheme.typography.headlineSmall) },
                    actions = {
                        Box {
                            TextButton(onClick = { sourceMenu = true }) {
                                Text(Sources.label(source), color = MaterialTheme.colorScheme.primary)
                            }
                            DropdownMenu(expanded = sourceMenu, onDismissRequest = { sourceMenu = false }) {
                                sourceOptions.forEach { (id, label) ->
                                    DropdownMenuItem(
                                        text = { Text(label) },
                                        onClick = {
                                            source = id
                                            Prefs.setSource(ctx, id)
                                            sourceMenu = false
                                        },
                                    )
                                }
                                DropdownMenuItem(
                                    text = { Text("All sources (Kotatsu parsers)…") },
                                    onClick = {
                                        sourceMenu = false
                                        nav.navigate("sources")
                                    },
                                )
                            }
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.background,
                    ),
                )
                SearchPill(onClick = { nav.navigate("search") }, placeholder = "Search manga, authors")
                FilterChipRow(
                    options = CatalogFilter.entries.map { it.name to it.label },
                    selectedKey = filter.name,
                    onSelect = { key -> filter = CatalogFilter.entries.firstOrNull { it.name == key } ?: CatalogFilter.ALL },
                )
                Spacer(Modifier.size(4.dp))
            }
        },
        bottomBar = { MangaDostBottomBar(nav, "explore") },
    ) { padding ->
        val pullState = rememberPullToRefreshState()
        PullToRefreshBox(
            isRefreshing = refreshing,
            onRefresh = refresh,
            state = pullState,
            modifier = Modifier.fillMaxSize().padding(padding),
            indicator = {
                PullToRefreshDefaults.Indicator(
                    state = pullState,
                    isRefreshing = refreshing,
                    modifier = Modifier.align(Alignment.TopCenter),
                    color = MaterialTheme.colorScheme.primary,
                    containerColor = MaterialTheme.colorScheme.surfaceVariant,
                )
            },
        ) {
            when {
                loading -> LoadingGrid()
                loadError != null -> {
                    val blocked = com.mangadost.app.isCaptchaError(loadError)
                    val verifyUrl = remember(loadError) { com.mangadost.app.blockedUrlFromError(loadError) }
                    ErrorState(loadError, onRetry = { attempt++ })
                    if (blocked && !captchaDismissed) {
                        AlertDialog(
                            onDismissRequest = { captchaDismissed = true },
                            title = { Text("Captcha required") },
                            text = { Text("This source requires solving a captcha to continue") },
                            confirmButton = {
                                if (verifyUrl != null) {
                                    TextButton(onClick = {
                                        captchaDismissed = true
                                        nav.navigate("verify/${routeArg(verifyUrl)}")
                                    }) { Text("Solve") }
                                }
                            },
                            dismissButton = {
                                TextButton(onClick = { captchaDismissed = true }) { Text("Close") }
                            },
                        )
                    }
                }
                else -> {
                    val list = items
                    if (list.isEmpty()) {
                        EmptyState(
                            title = "No results found",
                            subtitle = "Try another genre or switch to a different source.",
                            icon = Icons.Default.Search,
                        )
                    } else {
                        MangaGrid(
                            mangas = list,
                            onOpen = { m -> nav.navigate("detail/${m.source}/${routeArg(m.id)}") },
                            onLoadMore = loadMore,
                            loadingMore = loadingMore,
                            header = {
                                ExploreHeader(
                                    sort = sort,
                                    onSort = { sort = it },
                                    hideAdult = hideAdult,
                                    onToggleHideAdult = { hide ->
                                        hideAdult = hide
                                        com.mangadost.app.Nsfw.hideAdult = hide
                                        Prefs.setBool(ctx, "nsfw_disable", hide)
                                    },
                                    onAction = { route -> nav.navigate(route) },
                                    onRandom = {
                                        scope.launch {
                                            val pick: Manga? = try {
                                                withTimeoutOrNull(15_000L) {
                                                    withContext(Dispatchers.IO) {
                                                        MangaApi.browse(source, sort, genre = filter.genre, status = filter.status)
                                                    }
                                                }?.randomOrNull()
                                            } catch (e: Exception) {
                                                null
                                            }
                                            if (pick != null) nav.navigate("detail/${pick.source}/${routeArg(pick.id)}")
                                        }
                                    },
                                )
                            },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ExploreHeader(
    sort: String,
    onSort: (String) -> Unit,
    hideAdult: Boolean,
    onToggleHideAdult: (Boolean) -> Unit,
    onAction: (String) -> Unit,
    onRandom: () -> Unit,
) {
    Column(Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            SortChip("Popular", sort == "popular") { onSort("popular") }
            SortChip("Latest", sort == "latest") { onSort("latest") }
            Spacer(Modifier.width(8.dp))
            FilterChip(
                selected = hideAdult,
                onClick = { onToggleHideAdult(!hideAdult) },
                label = { Text(if (hideAdult) "NSFW hidden" else "Hide NSFW") },
                shape = MaterialTheme.shapes.small,
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.20f),
                    selectedLabelColor = MaterialTheme.colorScheme.primary,
                ),
            )
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(bottom = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            QuickAction("Local files", Icons.Default.List) { onAction("local") }
            QuickAction("Bookmarks", Icons.Default.Star) { onAction("bookmarks") }
            QuickAction("Downloads", Icons.Default.KeyboardArrowDown) { onAction("downloads") }
            QuickAction("Updates", Icons.Default.Notifications) { onAction("updates") }
            QuickAction("Surprise me", Icons.Default.PlayArrow, onClick = onRandom)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SortChip(label: String, selected: Boolean, onClick: () -> Unit) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = { Text(label) },
        shape = MaterialTheme.shapes.small,
        colors = FilterChipDefaults.filterChipColors(
            selectedContainerColor = MaterialTheme.colorScheme.secondary.copy(alpha = 0.20f),
            selectedLabelColor = MaterialTheme.colorScheme.secondary,
        ),
    )
}

@Composable
private fun QuickAction(label: String, icon: ImageVector, onClick: () -> Unit) {
    AssistChip(
        onClick = onClick,
        label = { Text(label) },
        leadingIcon = { Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp)) },
        colors = AssistChipDefaults.assistChipColors(
            containerColor = MaterialTheme.colorScheme.surface,
            labelColor = MaterialTheme.colorScheme.onSurface,
            leadingIconContentColor = MaterialTheme.colorScheme.primary,
        ),
    )
}
