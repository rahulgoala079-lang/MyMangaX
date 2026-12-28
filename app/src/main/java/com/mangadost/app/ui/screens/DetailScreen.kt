package com.mangadost.app.ui.screens

import com.mangadost.app.routeArg
import android.content.Intent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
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
import com.mangadost.app.ReaderFlags
import com.mangadost.app.VerifyState
import com.mangadost.app.Prefs
import androidx.compose.ui.window.Dialog
import androidx.compose.material3.Surface
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.DropdownMenu
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.List
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController
import com.mangadost.app.Chapter
import com.mangadost.app.CoverCache
import com.mangadost.app.Downloads
import com.mangadost.app.History
import com.mangadost.app.Library
import com.mangadost.app.Manga
import com.mangadost.app.MangaApi
import com.mangadost.app.KotatsuBridge
import com.mangadost.app.ReadLater
import com.mangadost.app.Sources
import com.mangadost.app.chapterLabel
import com.mangadost.app.formatDate
import com.mangadost.app.rememberApi
import com.mangadost.app.ui.components.EmptyState
import com.mangadost.app.ui.components.ErrorState
import com.mangadost.app.ui.components.MangaCard
import com.mangadost.app.ui.components.MangaCover
import com.mangadost.app.ui.components.ShimmerBox
import com.mangadost.app.ui.components.StatusPill
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DetailScreen(nav: NavHostController, source: String, id: String) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var attempt by remember { mutableStateOf(0) }

    val mangaRes = rememberApi("manga-$source-$id-$attempt") { MangaApi.manga(source, id) }
    val chapterRes = rememberApi("chapters-$source-$id-$attempt") { MangaApi.chapters(source, id) }
    val ratingRes = rememberApi("rating-$source-$id") { MangaApi.rating(source, id) }
    val relatedRes = rememberApi("related-$source-$id") { MangaApi.related(source, id) }

    var saved by remember { mutableStateOf(Library.isSaved(id)) }
    var readLater by remember { mutableStateOf(ReadLater.has(source, id)) }
    var ascending by remember { mutableStateOf(true) }
    var expanded by remember { mutableStateOf(false) }
    var readMode by remember { mutableStateOf(Prefs.str(ctx, "detail_read_mode", "read")) }
    var showChaptersSheet by remember { mutableStateOf(false) }
    var showGridOverview by remember { mutableStateOf(false) }
    var captchaDismissed by remember { mutableStateOf(false) }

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

    val listState = rememberLazyListState()
    val collapsed by remember {
        derivedStateOf { listState.firstVisibleItemIndex > 0 || listState.firstVisibleItemScrollOffset > 150 }
    }

    // Details can come back without a cover - keep the one we already showed in the list.
    val m: Manga? = mangaRes.data?.let { mm ->
        if (mm.coverUrl.isNullOrBlank()) mm.copy(coverUrl = CoverCache.get(source, id)) else mm
    }
    if (m?.coverUrl != null) remember(m.coverUrl) { CoverCache.put(source, id, m.coverUrl) }
    val ordered: List<Chapter> = chapterRes.data ?: emptyList()
    val shown: List<Chapter> = if (ascending) ordered else ordered.reversed()
    val history = History.find(source, id)
    val readIndex = if (history != null) ordered.indexOfFirst { it.id == history.chapterId } else -1
    val progress = if (ordered.isNotEmpty() && readIndex >= 0) ((readIndex + 1) * 100 / ordered.size) else 0
    val readIds: Set<String> = if (readIndex >= 0) {
        ordered.take(readIndex).map { it.id }.toSet() + ordered[readIndex].id
    } else {
        emptySet()
    }
    val nextChapter: Chapter? = when {
        ordered.isEmpty() -> null
        readIndex >= 0 -> ordered.getOrNull(readIndex + 1)
        else -> ordered.first()
    }
    val actionLabel: String = when {
        nextChapter == null -> "All caught up"
        readIndex >= 0 -> "Continue Ch. ${nextChapter.chapter.ifBlank { nextChapter.title }.ifBlank { "next" }}"
        else -> "Start Reading"
    }
    val rating = ratingRes.data
    val stars = if (rating != null) {
        val n = (rating / 2.0).coerceIn(0.0, 5.0).toInt()
        "★".repeat(n) + "☆".repeat(5 - n)
    } else {
        ""
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = {
                    AnimatedVisibility(visible = collapsed, enter = fadeIn(), exit = fadeOut()) {
                        Text(
                            text = m?.title ?: "",
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = { nav.popBackStack() }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    IconButton(onClick = {
                        val link = if (source == Sources.ATSU) "https://atsu.moe/title/$id" else "https://mangadex.org/title/$id"
                        val share = Intent(Intent.ACTION_SEND)
                        share.type = "text/plain"
                        share.putExtra(Intent.EXTRA_TEXT, link)
                        ctx.startActivity(Intent.createChooser(share, "Share"))
                    }) {
                        Icon(Icons.Default.Share, contentDescription = "Share")
                    }
                    IconButton(onClick = {
                        scope.launch {
                            for (c in ordered) Downloads.download(ctx, source, id, c)
                        }
                    }) {
                        Icon(Icons.Default.KeyboardArrowDown, contentDescription = "Download all chapters")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                ),
            )
        },
        bottomBar = {
            val mm = m
            if (mm != null) {
                DetailBottomBar(
                    readMode = readMode,
                    canRead = nextChapter != null,
                    saved = saved,
                    onChapters = { showChaptersSheet = true },
                    onGrid = { showGridOverview = true },
                    onBookmark = {
                        Library.toggle(ctx, mm)
                        saved = Library.isSaved(id)
                    },
                    onRead = {
                        ReaderFlags.incognito = readMode == "incognito"
                        nextChapter?.let { nav.navigate("reader/$source/${routeArg(id)}/${routeArg(it.id)}") }
                    },
                    onReadModeChange = { mode ->
                        readMode = mode
                        Prefs.setStr(ctx, "detail_read_mode", mode)
                    },
                )
            }
        },
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) {
            val error = mangaRes.error
            when {
                mangaRes.loading -> DetailSkeleton()
                error != null -> {
                    ErrorState(error, onRetry = { attempt++ })
                    val blocked = com.mangadost.app.isCaptchaError(error)
                    val verifyUrl = remember(error) { com.mangadost.app.blockedUrlFromError(error) }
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
                m == null -> EmptyState("Manga not found", "This title is no longer available from the source.")
                else -> {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(bottom = 40.dp),
                    ) {
                        item(key = "header") {
                            DetailHeader(
                                manga = m,
                                stars = stars,
                                saved = saved,
                                readLater = readLater,
                                actionLabel = actionLabel,
                                canRead = nextChapter != null,
                                onRead = {
                                    nextChapter?.let { nav.navigate("reader/$source/${routeArg(id)}/${routeArg(it.id)}") }
                                },
                                onToggleLibrary = {
                                    Library.toggle(ctx, m)
                                    saved = Library.isSaved(id)
                                },
                                onToggleReadLater = {
                                    ReadLater.toggle(ctx, source, id)
                                    readLater = ReadLater.has(source, id)
                                },
                            )
                        }
                        item(key = "synopsis") {
                            Synopsis(
                                text = m.description,
                                expanded = expanded,
                                onToggle = { expanded = !expanded },
                            )
                        }
                        item(key = "info") {
                            InfoCard(
                                source = source,
                                status = m.status,
                                rating = rating,
                                chapterCount = ordered.size,
                                progress = progress,
                            )
                        }
                        val related = relatedRes.data ?: emptyList()
                        if (related.isNotEmpty()) {
                            item(key = "related") {
                                Text(
                                    text = "Related manga",
                                    style = MaterialTheme.typography.titleMedium,
                                    modifier = Modifier.padding(start = 16.dp, top = 16.dp, bottom = 8.dp),
                                )
                                LazyRow(
                                    contentPadding = PaddingValues(horizontal = 16.dp),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    itemsIndexed(related, key = { index, r -> "${r.source}:${r.id}_$index" }) { _, r ->
                                        MangaCard(
                                            manga = r,
                                            onClick = { nav.navigate("detail/${r.source}/${routeArg(r.id)}") },
                                            modifier = Modifier.width(104.dp),
                                        )
                                    }
                                }
                            }
                        }
                        item(key = "chapters-header") {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 16.dp, end = 8.dp, top = 18.dp, bottom = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text("Chapters", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                                Text(
                                    text = "${ordered.size} total",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                TextButton(onClick = { ascending = !ascending }) {
                                    Text(if (ascending) "Ascending" else "Descending")
                                    Icon(Icons.Default.KeyboardArrowDown, contentDescription = null, modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                        if (ordered.isEmpty()) {
                            item(key = "no-chapters") {
                                val chapterError = chapterRes.error
                                if (chapterError != null) {
                                    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp)) {
                                        Text(
                                            text = "Couldn't load the chapter list",
                                            style = MaterialTheme.typography.bodyMedium,
                                        )
                                        Text(
                                            text = chapterError,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                        TextButton(onClick = { attempt++ }) { Text("Retry") }
                                        if (Sources.isKotatsu(source)) {
                                            val verifyUrl = remember(source, id) { KotatsuBridge.mangaPageUrl(source, id) }
                                            if (verifyUrl != null) {
                                                TextButton(onClick = { nav.navigate("verify/${routeArg(verifyUrl)}") }) {
                                                    Text("Verify in WebView")
                                                }
                                            }
                                        }
                                    }
                                } else {
                                    Text(
                                        text = if (chapterRes.loading) "Loading chapters…" else "No chapters available yet.",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 16.dp),
                                    )
                                }
                            }
                        } else {
                            itemsIndexed(shown, key = { index, ch -> "${ch.id}_$index" }) { _, c ->
                                ChapterItem(
                                    chapter = c,
                                    read = readIds.contains(c.id),
                                    current = c.id == history?.chapterId,
                                    onOpen = { nav.navigate("reader/$source/${routeArg(id)}/${routeArg(c.id)}") },
                                    onDownload = {
                                        val state = Downloads.state(c.id)
                                        if (state != null && state.state == "done") {
                                            Downloads.remove(ctx, c.id)
                                        } else if (state == null || state.state == "failed") {
                                            scope.launch { Downloads.download(ctx, source, id, c) }
                                        }
                                    },
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showChaptersSheet) {
        ModalBottomSheet(
            onDismissRequest = { showChaptersSheet = false },
            containerColor = MaterialTheme.colorScheme.surface,
        ) {
            Text(
                text = "Chapters (${ordered.size})",
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            )
            LazyColumn(Modifier.fillMaxWidth().padding(bottom = 24.dp)) {
                itemsIndexed(shown, key = { index, ch -> "sheet_${ch.id}_$index" }) { _, c ->
                    ChapterItem(
                        chapter = c,
                        read = readIds.contains(c.id),
                        current = c.id == history?.chapterId,
                        onOpen = {
                            showChaptersSheet = false
                            ReaderFlags.incognito = readMode == "incognito"
                            nav.navigate("reader/$source/${routeArg(id)}/${routeArg(c.id)}")
                        },
                        onDownload = { scope.launch { Downloads.download(ctx, source, id, c) } },
                    )
                }
            }
        }
    }

    if (showGridOverview) {
        Dialog(onDismissRequest = { showGridOverview = false }) {
            Surface(shape = RoundedCornerShape(20.dp), color = MaterialTheme.colorScheme.surface) {
                Column(Modifier.padding(16.dp)) {
                    Text("Chapter overview", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(10.dp))
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(5),
                        modifier = Modifier.fillMaxWidth().height(320.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        itemsIndexed(shown, key = { index, ch -> "grid_${ch.id}_$index" }) { _, c ->
                            val label = c.chapter.ifBlank { c.title }.ifBlank { "?" }
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(
                                        if (readIds.contains(c.id)) MaterialTheme.colorScheme.surfaceVariant
                                        else MaterialTheme.colorScheme.primaryContainer
                                    )
                                    .clickable {
                                        showGridOverview = false
                                        ReaderFlags.incognito = readMode == "incognito"
                                        nav.navigate("reader/$source/${routeArg(id)}/${routeArg(c.id)}")
                                    }
                                    .padding(vertical = 10.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(label, style = MaterialTheme.typography.labelMedium, maxLines = 1)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DetailBottomBar(
    readMode: String,
    canRead: Boolean,
    saved: Boolean,
    onChapters: () -> Unit,
    onGrid: () -> Unit,
    onBookmark: () -> Unit,
    onRead: () -> Unit,
    onReadModeChange: (String) -> Unit,
) {
    var menu by remember { mutableStateOf(false) }
    Surface(
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 3.dp,
        shadowElevation = 10.dp,
        shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp),
    ) {
        Column(Modifier.fillMaxWidth().navigationBarsPadding()) {
            Box(Modifier.fillMaxWidth().padding(top = 8.dp), contentAlignment = Alignment.Center) {
                Box(
                    Modifier
                        .width(36.dp)
                        .height(4.dp)
                        .clip(RoundedCornerShape(50))
                        .background(MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f))
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onChapters) {
                    Icon(Icons.Default.List, contentDescription = "Chapters")
                }
                IconButton(onClick = onGrid) {
                    Icon(Icons.Default.Menu, contentDescription = "Chapter overview")
                }
                IconButton(onClick = onBookmark) {
                    Icon(
                        imageVector = if (saved) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                        contentDescription = "Bookmark",
                        tint = if (saved) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Spacer(Modifier.weight(1f))
                Button(
                    onClick = onRead,
                    enabled = canRead,
                    shape = RoundedCornerShape(topStart = 50.dp, bottomStart = 50.dp, topEnd = 0.dp, bottomEnd = 0.dp),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                ) {
                    Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(if (readMode == "incognito") "Incognito" else "Read")
                }
                Box {
                    OutlinedButton(
                        onClick = { menu = true },
                        shape = RoundedCornerShape(topEnd = 50.dp, bottomEnd = 50.dp, topStart = 0.dp, bottomStart = 0.dp),
                        contentPadding = PaddingValues(horizontal = 4.dp, vertical = 10.dp),
                    ) {
                        Icon(Icons.Default.KeyboardArrowDown, contentDescription = "Reading mode")
                    }
                    DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                        DropdownMenuItem(
                            text = { Text("Read") },
                            onClick = { onReadModeChange("read"); menu = false },
                        )
                        DropdownMenuItem(
                            text = { Text("Incognito") },
                            onClick = { onReadModeChange("incognito"); menu = false },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DetailHeader(
    manga: Manga,
    stars: String,
    saved: Boolean,
    readLater: Boolean,
    actionLabel: String,
    canRead: Boolean,
    onRead: () -> Unit,
    onToggleLibrary: () -> Unit,
    onToggleReadLater: () -> Unit,
) {
    val bg = MaterialTheme.colorScheme.background
    Box(Modifier.fillMaxWidth()) {
        Box(Modifier.fillMaxWidth().height(300.dp)) {
            MangaCover(
                url = manga.coverUrl,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop,
            )
            Box(
                Modifier.matchParentSize().background(
                    Brush.verticalGradient(
                        0f to bg.copy(alpha = 0.45f),
                        0.55f to bg.copy(alpha = 0.88f),
                        1f to bg,
                    )
                )
            )
        }
        Column(Modifier.fillMaxWidth().padding(top = 44.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                verticalAlignment = Alignment.Bottom,
            ) {
                MangaCover(
                    url = manga.coverUrl,
                    modifier = Modifier
                        .width(112.dp)
                        .height(168.dp)
                        .shadow(10.dp, RoundedCornerShape(12.dp))
                        .clip(RoundedCornerShape(12.dp)),
                )
                Spacer(Modifier.width(16.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        text = manga.title,
                        style = MaterialTheme.typography.titleLarge,
                        maxLines = 4,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (manga.authors.isNotBlank()) {
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = manga.authors,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        StatusPill(manga.status)
                        val year = manga.year
                        if (year != null && year > 0) {
                            Text(
                                text = year.toString(),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Button(
                    onClick = onRead,
                    enabled = canRead,
                    modifier = Modifier.weight(1f).height(48.dp),
                ) {
                    Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(actionLabel, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                OutlinedButton(
                    onClick = onToggleLibrary,
                    modifier = Modifier.weight(1f).height(48.dp),
                ) {
                    Icon(
                        imageVector = if (saved) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                        tint = if (saved) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(if (saved) "In Library" else "Add to Library", maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TextButton(onClick = onToggleReadLater) {
                    Icon(
                        imageVector = if (readLater) Icons.Default.Check else Icons.Default.Add,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(if (readLater) "In Read later" else "Read later")
                }
                Spacer(Modifier.weight(1f))
                if (stars.isNotBlank()) {
                    Text(
                        text = stars,
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.padding(end = 12.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun Synopsis(text: String, expanded: Boolean, onToggle: () -> Unit) {
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) {
        Text("Synopsis", style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(6.dp))
        if (text.isBlank()) {
            Text(
                text = "No synopsis available for this title yet.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            Text(
                text = text,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = if (expanded) Int.MAX_VALUE else 4,
                overflow = TextOverflow.Ellipsis,
            )
            if (text.length > 160) {
                TextButton(onClick = onToggle, contentPadding = PaddingValues(0.dp)) {
                    Text(if (expanded) "Show less" else "Read more")
                }
            }
        }
    }
}

@Composable
private fun InfoCard(source: String, status: String, rating: Double?, chapterCount: Int, progress: Int) {
    Card(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    ) {
        Column(Modifier.padding(16.dp)) {
            InfoRow("Source", Sources.label(source))
            InfoRow("Status", status.replaceFirstChar { it.uppercase() }.ifBlank { "Unknown" })
            InfoRow("Rating", if (rating != null) String.format("%.1f / 10", rating) else "Not rated")
            InfoRow("Chapters", if (chapterCount == 0) "None yet" else "$chapterCount chapters")
            Row(Modifier.padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "Progress",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.width(92.dp),
                )
                LinearProgressIndicator(
                    progress = { progress / 100f },
                    modifier = Modifier.weight(1f),
                    trackColor = MaterialTheme.colorScheme.surfaceVariant,
                )
                Spacer(Modifier.width(10.dp))
                Text("$progress%", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun InfoRow(label: String, value: String) {
    Row(Modifier.padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.width(92.dp),
        )
        Text(value, style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
private fun ChapterItem(
    chapter: Chapter,
    read: Boolean,
    current: Boolean,
    onOpen: () -> Unit,
    onDownload: () -> Unit,
) {
    val state = Downloads.state(chapter.id)
    val done = state != null && state.state == "done"
    val busy = state != null && state.state == "downloading"
    val failed = state != null && state.state == "failed"
    val dim = if (read && !current) 0.5f else 1f

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onOpen)
            .padding(start = 16.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = chapterLabel(chapter),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = dim),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                if (current) {
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "Reading",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f))
                            .padding(horizontal = 8.dp, vertical = 3.dp),
                    )
                }
            }
            val date = formatDate(chapter.publishAt)
            Text(
                text = when {
                    busy -> "Downloading ${state?.progress ?: 0}/${state?.total ?: 0}"
                    done -> if (date.isNotBlank()) "$date · Saved" else "Saved on device"
                    date.isNotBlank() -> date
                    else -> if (read) "Read" else "Unread"
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = if (read) 0.6f else 1f),
            )
        }
        IconButton(onClick = onDownload) {
            when {
                busy -> Text("${state?.progress ?: 0}/${state?.total ?: 0}", style = MaterialTheme.typography.labelSmall)
                done -> Icon(
                    Icons.Default.Check,
                    contentDescription = "Remove download",
                    tint = Color(0xFF3FB950),
                )
                failed -> Icon(
                    Icons.Default.Refresh,
                    contentDescription = "Retry download",
                    tint = MaterialTheme.colorScheme.primary,
                )
                else -> Icon(
                    Icons.Default.KeyboardArrowDown,
                    contentDescription = "Download chapter",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun DetailSkeleton() {
    Column(Modifier.fillMaxSize().padding(16.dp)) {
        Row {
            ShimmerBox(Modifier.width(112.dp).height(168.dp), RoundedCornerShape(12.dp))
            Spacer(Modifier.width(16.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                ShimmerBox(Modifier.fillMaxWidth().height(20.dp), RoundedCornerShape(6.dp))
                ShimmerBox(Modifier.fillMaxWidth(0.7f).height(20.dp), RoundedCornerShape(6.dp))
                ShimmerBox(Modifier.fillMaxWidth(0.5f).height(14.dp), RoundedCornerShape(6.dp))
                ShimmerBox(Modifier.width(80.dp).height(24.dp), RoundedCornerShape(50))
            }
        }
        Spacer(Modifier.height(24.dp))
        ShimmerBox(Modifier.fillMaxWidth().height(48.dp), RoundedCornerShape(24.dp))
        Spacer(Modifier.height(20.dp))
        repeat(4) {
            ShimmerBox(Modifier.fillMaxWidth().height(14.dp), RoundedCornerShape(6.dp))
            Spacer(Modifier.height(10.dp))
        }
    }
}
