package com.mangadost.app.ui.screens

import com.mangadost.app.routeArg
import android.content.pm.ActivityInfo
import android.content.res.Configuration
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.VerticalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.List
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.CircularProgressIndicator
import com.mangadost.app.VerifyState
import com.mangadost.app.ReaderFlags
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import com.mangadost.app.Sources
import com.mangadost.app.PageReferer
import com.mangadost.app.KotatsuBridge
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController
import coil.compose.AsyncImage
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import coil.request.ImageRequest
import com.mangadost.app.Bookmark
import com.mangadost.app.Bookmarks
import com.mangadost.app.Chapter
import com.mangadost.app.ChapterPages
import com.mangadost.app.Downloads
import com.mangadost.app.History
import com.mangadost.app.Nsfw
import com.mangadost.app.LocalBooks
import com.mangadost.app.LocalStore
import com.mangadost.app.MangaApi
import com.mangadost.app.Prefs
import com.mangadost.app.chapterLabel
import com.mangadost.app.findActivity
import com.mangadost.app.formatDate
import com.mangadost.app.readerColorFilter
import com.mangadost.app.rememberApi
import com.mangadost.app.savePage
import com.mangadost.app.ui.components.EmptyState
import com.mangadost.app.ui.components.ErrorState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

const val MODE_STANDARD = "standard"
const val MODE_RTL = "rtl"
const val MODE_VERTICAL = "vertical"
const val MODE_WEBTOON = "webtoon"

@Composable
fun PageImage(url: String, filter: ColorFilter?, modifier: Modifier = Modifier) {
    val ctx = LocalContext.current
    if (url.isBlank()) {
        Box(modifier, contentAlignment = Alignment.Center) {
            CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
        }
        return
    }
    var attempt by remember(url) { mutableIntStateOf(0) }
    var state by remember(url) { mutableIntStateOf(0) } // 0 loading, 1 success, 2 error
    var errorText by remember(url) { mutableStateOf("") }
    val model = remember(url, attempt) {
        val request = ImageRequest.Builder(ctx).data(url).crossfade(true)
        val referer = PageReferer.current?.takeIf { it.isNotBlank() } ?: com.mangadost.app.refererFor(url)
        if (referer.isNotEmpty()) request.setHeader("Referer", referer)
        request.build()
    }
    Box(modifier, contentAlignment = Alignment.Center) {
        AsyncImage(
            model = model,
            contentDescription = null,
            contentScale = ContentScale.Fit,
            colorFilter = filter,
            modifier = Modifier.fillMaxSize(),
            onLoading = { state = 0 },
            onSuccess = { state = 1 },
            onError = { e ->
                state = 2
                val t = e.result.throwable
                errorText = "${t::class.simpleName}: ${t.message}\nHost: ${url.toHttpUrlOrNull()?.host ?: "?"}"
            },
        )
        if (state == 0) {
            CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
        }
        if (state == 2) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(16.dp)) {
                Text(
                    text = "Couldn't load this page",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                if (errorText.isNotBlank()) {
                    Text(
                        text = errorText,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                TextButton(onClick = {
                    attempt++
                    state = 0
                }) { Text("Retry") }
            }
        }
    }
}

/** A webtoon strip page: fills the width and keeps the image's own aspect ratio. */
@Composable
fun WebtoonPage(url: String, filter: ColorFilter?) {
    val ctx = LocalContext.current
    if (url.isBlank()) {
        Box(
            modifier = Modifier.fillMaxWidth().height(320.dp),
            contentAlignment = Alignment.Center,
        ) {
            CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
        }
        return
    }
    var attempt by remember(url) { mutableIntStateOf(0) }
    var state by remember(url) { mutableIntStateOf(0) } // 0 loading, 1 success, 2 error
    var errorText by remember(url) { mutableStateOf("") }
    val model = remember(url, attempt) {
        val request = ImageRequest.Builder(ctx).data(url).crossfade(true)
        val referer = PageReferer.current?.takeIf { it.isNotBlank() } ?: com.mangadost.app.refererFor(url)
        if (referer.isNotEmpty()) request.setHeader("Referer", referer)
        request.build()
    }
    var ratio by remember(url) { mutableStateOf(0f) }
    Box(
        modifier = if (ratio > 0f) {
            Modifier.fillMaxWidth().aspectRatio(ratio)
        } else {
            Modifier.fillMaxWidth().height(320.dp)
        },
        contentAlignment = Alignment.Center,
    ) {
        AsyncImage(
            model = model,
            contentDescription = null,
            contentScale = ContentScale.FillWidth,
            colorFilter = filter,
            modifier = Modifier.fillMaxSize(),
            onLoading = { state = 0 },
            onSuccess = { s ->
                state = 1
                val d = s.result.drawable
                if (d.intrinsicWidth > 0 && d.intrinsicHeight > 0) {
                    ratio = d.intrinsicWidth.toFloat() / d.intrinsicHeight.toFloat()
                }
            },
            onError = { e ->
                state = 2
                val t = e.result.throwable
                errorText = "${t::class.simpleName}: ${t.message}\nHost: ${url.toHttpUrlOrNull()?.host ?: "?"}"
            },
        )
        if (state == 0) {
            CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
        }
        if (state == 2) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(16.dp)) {
                Text(
                    text = "Couldn't load this page",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                if (errorText.isNotBlank()) {
                    Text(
                        text = errorText,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                TextButton(onClick = {
                    attempt++
                    state = 0
                }) { Text("Retry") }
            }
        }
    }
}

private fun clampOffset(offset: Offset, scale: Float, width: Float, height: Float): Offset {
    val maxX = (scale - 1f) * width / 2f
    val maxY = (scale - 1f) * height / 2f
    return Offset(offset.x.coerceIn(-maxX, maxX), offset.y.coerceIn(-maxY, maxY))
}

/**
 * A reader page with pinch-to-zoom and double-tap zoom.
 * Panning and pinch gestures are only consumed while zoomed, so the pager keeps working at 1x.
 */
@Composable
fun ZoomablePage(url: String, filter: ColorFilter?, onTap: () -> Unit, modifier: Modifier = Modifier) {
    var scale by remember(url) { mutableFloatStateOf(1f) }
    var offset by remember(url) { mutableStateOf(Offset.Zero) }
    Box(
        modifier = modifier
            .fillMaxSize()
            .pointerInput(url) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    do {
                        val event = awaitPointerEvent()
                        val pressed = event.changes.count { it.pressed }
                        if (pressed > 1) {
                            val zoom = event.calculateZoom()
                            val pan = event.calculatePan()
                            val newScale = (scale * zoom).coerceIn(1f, 4f)
                            scale = newScale
                            offset = if (newScale > 1f) {
                                clampOffset(offset + pan, newScale, size.width.toFloat(), size.height.toFloat())
                            } else {
                                Offset.Zero
                            }
                            event.changes.forEach { it.consume() }
                        } else if (scale > 1f) {
                            val pan = event.calculatePan()
                            offset = clampOffset(offset + pan, scale, size.width.toFloat(), size.height.toFloat())
                            event.changes.forEach { it.consume() }
                        }
                    } while (event.changes.any { it.pressed })
                }
            }
            .pointerInput(url) {
                detectTapGestures(
                    onTap = { onTap() },
                    onDoubleTap = {
                        if (scale > 1f) {
                            scale = 1f
                            offset = Offset.Zero
                        } else {
                            scale = 2.5f
                        }
                    },
                )
            },
    ) {
        PageImage(
            url = url,
            filter = filter,
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                    translationX = offset.x
                    translationY = offset.y
                },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReaderScreen(
    nav: NavHostController,
    source: String,
    mangaId: String,
    chapterId: String,
    initialPage: Int,
) {
    val ctx = LocalContext.current
    var attempt by remember { mutableStateOf(0) }

    // HTML sources want the chapter page itself as Referer for their page images.
    val chapterReferer = remember(source, chapterId) {
        if (Sources.isKotatsu(source)) KotatsuBridge.chapterPageUrl(source, chapterId) else null
    }
    LaunchedEffect(chapterReferer) { PageReferer.current = chapterReferer }
    DisposableEffect(Unit) {
        onDispose {
            PageReferer.current = null
            ReaderFlags.incognito = false
        }
    }

    // The captcha WebView closed: retry the pages load automatically.
    var seenVerify by remember { mutableIntStateOf(VerifyState.counter) }
    val verifyCounter = VerifyState.counter
    LaunchedEffect(verifyCounter) {
        if (verifyCounter != seenVerify) {
            seenVerify = verifyCounter
            attempt++
        }
    }
    val res = rememberApi("pages-$source-$chapterId-$attempt") {
        val local = Downloads.localPages(ctx, source, chapterId)
        when {
            local != null -> ChapterPages(local)
            // kotatsu-parsers gallery chapters: page images resolve in the background while you read
            Sources.isKotatsu(source) -> KotatsuBridge.pagesLazy(source, chapterId)
            else -> MangaApi.pages(source, chapterId)
        }
    }
    val chapRes = rememberApi("chapter-$source-$chapterId") { MangaApi.chapter(source, chapterId) }
    val mangaRes = rememberApi("manga-$source-$mangaId") { MangaApi.manga(source, mangaId) }
    val chaptersRes = rememberApi("chapters-$source-$mangaId") { MangaApi.chapters(source, mangaId) }

    var mode by remember { mutableStateOf(Prefs.readMode(ctx, mangaId)) }
    var autoScroll by remember { mutableStateOf(Prefs.autoScroll(ctx)) }
    var twoPages by remember { mutableStateOf(Prefs.twoPages(ctx)) }
    var colorFix by remember { mutableStateOf(Prefs.colorCorrection(ctx)) }
    var currentPage by remember { mutableStateOf(initialPage.coerceAtLeast(0)) }
    var barsVisible by remember { mutableStateOf(true) }
    var showMenu by remember { mutableStateOf(false) }
    var showChapters by remember { mutableStateOf(false) }
    var bookmarked by remember { mutableStateOf(Bookmarks.has(chapterId)) }
    var captchaDismissed by remember { mutableStateOf(false) }
    var seek by remember { mutableStateOf<Float?>(null) }

    val landscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE
    val spread = twoPages && landscape && (mode == MODE_STANDARD || mode == MODE_RTL)
    val scope = rememberCoroutineScope()
    val filter = readerColorFilter(colorFix)

    val chapters: List<Chapter> = chaptersRes.data ?: emptyList()
    val chapterIndex = chapters.indexOfFirst { it.id == chapterId }
    val prevChapter = if (chapterIndex > 0) chapters[chapterIndex - 1] else null
    val nextChapter = if (chapterIndex >= 0 && chapterIndex + 1 < chapters.size) chapters[chapterIndex + 1] else null

    val openChapter: (Chapter) -> Unit = { c ->
        nav.navigate("reader/$source/${routeArg(mangaId)}/${routeArg(c.id)}") {
            popUpTo("reader/$source/$mangaId/$chapterId") { inclusive = true }
        }
    }

    Box(Modifier.fillMaxSize().background(Color.Black)) {
        val error = res.error
        when {
            res.loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
            }
            error != null -> Column(
                modifier = Modifier.fillMaxSize(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                ErrorState(error, onRetry = { attempt++ })
                val blocked = error.contains("403") || error.contains("503") ||
                    error.contains("Cloudflare", true) || error.contains("blocked", true)
                if (blocked && !captchaDismissed) {
                    if (chapterReferer != null) {
                        TextButton(onClick = { nav.navigate("verify/${routeArg(chapterReferer)}") }) {
                            Text("Verify in WebView")
                        }
                    }
                    AlertDialog(
                        onDismissRequest = { captchaDismissed = true },
                        title = { Text("Captcha required") },
                        text = { Text("This source requires solving a captcha to continue") },
                        confirmButton = {
                            if (chapterReferer != null) {
                                TextButton(onClick = {
                                    captchaDismissed = true
                                    nav.navigate("verify/${routeArg(chapterReferer)}")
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
                val pages = res.data
                if (pages == null || pages.urls.isEmpty()) {
                    EmptyState(
                        title = "No pages found",
                        subtitle = "This chapter has no pages on the source.",
                        icon = Icons.Default.Info,
                    )
                } else {
                    val files = pages.urls
                    val count = files.size
                    val pageUrl: (Int) -> String = { i -> files[i] }
                    val toggleBars: () -> Unit = { barsVisible = !barsVisible }

                    LaunchedEffect(currentPage, chapterId) {
                        val m = mangaRes.data ?: return@LaunchedEffect
                        // Incognito reading: never record history / progress.
                        if (ReaderFlags.incognito) return@LaunchedEffect
                        // Incognito mode for NSFW manga: do not record reading history.
                        if (m.adult && Nsfw.incognito != "disable") return@LaunchedEffect
                        val label = chapRes.data?.let { chapterLabel(it) } ?: ""
                        History.touch(ctx, m, chapterId, label, currentPage, count)
                    }

                    // Delete-after-reading: when the last page is reached, remove the downloaded files.
                    LaunchedEffect(currentPage, chapterId, count) {
                        if (count > 0 && currentPage >= count - 1 && Prefs.bool(ctx, "delete_after_reading", false)) {
                            if (Downloads.isDownloaded(chapterId)) {
                                kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                                    Downloads.remove(ctx, chapterId)
                                }
                            }
                        }
                    }

                    val pager = rememberPagerState(
                        initialPage = (currentPage / (if (spread) 2 else 1)).coerceIn(
                            0,
                            maxOf(0, (if (spread) (count + 1) / 2 else count) - 1),
                        ),
                        pageCount = { if (spread) (count + 1) / 2 else count },
                    )
                    val vPager = rememberPagerState(
                        initialPage = currentPage.coerceIn(0, count - 1),
                        pageCount = { count },
                    )
                    val listState = rememberLazyListState(
                        initialFirstVisibleItemIndex = currentPage.coerceIn(0, count - 1),
                    )

                    LaunchedEffect(mode, spread) {
                        snapshotFlow {
                            when (mode) {
                                MODE_WEBTOON -> listState.firstVisibleItemIndex
                                MODE_VERTICAL -> vPager.currentPage
                                else -> pager.currentPage * (if (spread) 2 else 1)
                            }
                        }.collect { currentPage = it }
                    }

                    LaunchedEffect(mode) {
                        when (mode) {
                            MODE_WEBTOON -> listState.scrollToItem(currentPage.coerceIn(0, count - 1))
                            MODE_VERTICAL -> vPager.scrollToPage(currentPage.coerceIn(0, count - 1))
                            else -> pager.scrollToPage((currentPage / (if (spread) 2 else 1)).coerceIn(0, pager.pageCount - 1))
                        }
                    }

                    val scrollToPage: suspend (Int) -> Unit = { target ->
                        val t = target.coerceIn(0, count - 1)
                        when (mode) {
                            MODE_WEBTOON -> listState.scrollToItem(t)
                            MODE_VERTICAL -> vPager.scrollToPage(t)
                            else -> pager.scrollToPage(if (spread) t / 2 else t)
                        }
                    }

                    when (mode) {
                        MODE_WEBTOON -> {
                            LaunchedEffect(autoScroll) {
                                if (autoScroll) {
                                    while (true) {
                                        delay(40)
                                        listState.scrollBy(6f)
                                    }
                                }
                            }
                            LazyColumn(
                                state = listState,
                                modifier = Modifier.fillMaxSize().pointerInput(mode) {
                                    detectTapGestures(onTap = { toggleBars() })
                                },
                            ) {
                                items(count, key = { it }) { index ->
                                    WebtoonPage(pageUrl(index), filter)
                                }
                            }
                        }
                        MODE_VERTICAL -> {
                            LaunchedEffect(autoScroll) {
                                if (autoScroll) {
                                    while (true) {
                                        delay(8000)
                                        if (vPager.currentPage < count - 1) vPager.animateScrollToPage(vPager.currentPage + 1)
                                    }
                                }
                            }
                            VerticalPager(
                                state = vPager,
                                modifier = Modifier.fillMaxSize(),
                                beyondViewportPageCount = 1,
                            ) { index ->
                                ZoomablePage(url = pageUrl(index), filter = filter, onTap = toggleBars)
                            }
                        }
                        else -> {
                            val rtl = mode == MODE_RTL
                            LaunchedEffect(autoScroll) {
                                if (autoScroll) {
                                    while (true) {
                                        delay(8000)
                                        if (pager.currentPage < pager.pageCount - 1) pager.animateScrollToPage(pager.currentPage + 1)
                                    }
                                }
                            }
                            HorizontalPager(
                                state = pager,
                                reverseLayout = rtl,
                                modifier = Modifier.fillMaxSize(),
                                beyondViewportPageCount = 1,
                            ) { index ->
                                if (spread) {
                                    val first = index * 2
                                    Row(Modifier.fillMaxSize()) {
                                        PageImage(pageUrl(first), filter, Modifier.weight(1f).fillMaxSize())
                                        if (first + 1 < count) {
                                            PageImage(pageUrl(first + 1), filter, Modifier.weight(1f).fillMaxSize())
                                        }
                                    }
                                } else {
                                    ZoomablePage(url = pageUrl(index), filter = filter, onTap = toggleBars)
                                }
                            }
                        }
                    }

                    // ---- top bar: fades in/out on centre tap ----
                    AnimatedVisibility(
                        visible = barsVisible,
                        enter = fadeIn(),
                        exit = fadeOut(),
                        modifier = Modifier.align(Alignment.TopCenter),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(
                                    Brush.verticalGradient(
                                        listOf(Color.Black.copy(alpha = 0.86f), Color.Transparent),
                                    )
                                )
                                .statusBarsPadding()
                                .padding(horizontal = 4.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            IconButton(onClick = { nav.popBackStack() }) {
                                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = Color.White)
                            }
                            Column(Modifier.weight(1f)) {
                                Text(
                                    text = mangaRes.data?.title ?: "",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = Color.White,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = chapRes.data?.let { chapterLabel(it) } ?: "",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color.White.copy(alpha = 0.72f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            IconButton(onClick = { showChapters = true }) {
                                Icon(Icons.Default.List, contentDescription = "Chapters", tint = Color.White)
                            }
                        }
                    }

                    // ---- bottom bar: page slider, chapter prev/next, reading settings ----
                    AnimatedVisibility(
                        visible = barsVisible,
                        enter = fadeIn(),
                        exit = fadeOut(),
                        modifier = Modifier.align(Alignment.BottomCenter),
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(
                                    Brush.verticalGradient(
                                        listOf(Color.Transparent, Color.Black.copy(alpha = 0.92f)),
                                    )
                                )
                                .navigationBarsPadding()
                                .padding(horizontal = 8.dp, vertical = 8.dp),
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = "${currentPage + 1} / $count",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = Color.White,
                                    modifier = Modifier.padding(horizontal = 8.dp),
                                )
                                Slider(
                                    value = (seek ?: currentPage.toFloat()).coerceIn(0f, (count - 1).toFloat()),
                                    onValueChange = { seek = it },
                                    onValueChangeFinished = {
                                        val target = (seek ?: currentPage.toFloat()).roundToInt().coerceIn(0, count - 1)
                                        seek = null
                                        scope.launch { scrollToPage(target) }
                                    },
                                    valueRange = 0f..(count - 1).toFloat(),
                                    steps = maxOf(0, count - 2),
                                    modifier = Modifier.weight(1f),
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                IconButton(
                                    onClick = { scope.launch { scrollToPage(currentPage - 1) } },
                                    enabled = currentPage > 0,
                                ) {
                                    Icon(
                                        Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                                        contentDescription = "Previous page",
                                        tint = if (currentPage > 0) Color.White else Color.White.copy(alpha = 0.3f),
                                    )
                                }
                                TextButton(onClick = { prevChapter?.let { openChapter(it) } }, enabled = prevChapter != null) {
                                    Text(
                                        text = "Prev chapter",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if (prevChapter != null) Color.White else Color.White.copy(alpha = 0.3f),
                                    )
                                }
                                Spacer(Modifier.weight(1f))
                                TextButton(onClick = { nextChapter?.let { openChapter(it) } }, enabled = nextChapter != null) {
                                    Text(
                                        text = "Next chapter",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if (nextChapter != null) Color.White else Color.White.copy(alpha = 0.3f),
                                    )
                                }
                                IconButton(
                                    onClick = { scope.launch { scrollToPage(currentPage + 1) } },
                                    enabled = currentPage < count - 1,
                                ) {
                                    Icon(
                                        Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                        contentDescription = "Next page",
                                        tint = if (currentPage < count - 1) Color.White else Color.White.copy(alpha = 0.3f),
                                    )
                                }
                                IconButton(onClick = { showMenu = true }) {
                                    Icon(Icons.Default.MoreVert, contentDescription = "Reading settings", tint = Color.White)
                                }
                            }
                        }
                    }

                    if (showChapters) {
                        ModalBottomSheet(onDismissRequest = { showChapters = false }) {
                            ChapterSheet(
                                nav = nav,
                                source = source,
                                mangaId = mangaId,
                                currentChapterId = chapterId,
                                chapters = chapters,
                                onPick = { id ->
                                    showChapters = false
                                    nav.navigate("reader/$source/${routeArg(mangaId)}/${routeArg(id)}") {
                                        popUpTo("reader/$source/$mangaId/$chapterId") { inclusive = true }
                                    }
                                },
                            )
                        }
                    }

                    if (showMenu) {
                        ModalBottomSheet(onDismissRequest = { showMenu = false }) {
                            Column(
                                Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(16.dp),
                            ) {
                                Text(mangaRes.data?.title ?: "", style = MaterialTheme.typography.titleMedium)
                                Text(chapRes.data?.let { chapterLabel(it) } ?: "", style = MaterialTheme.typography.bodySmall)

                                Spacer(Modifier.height(12.dp))
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    TextButton(onClick = {
                                        showMenu = false
                                        scope.launch {
                                            try {
                                                val msg = savePage(ctx, pageUrl(currentPage.coerceIn(0, count - 1)))
                                                Toast.makeText(ctx, msg, Toast.LENGTH_SHORT).show()
                                            } catch (e: Exception) {
                                                Toast.makeText(ctx, "Save failed: ${e.message}", Toast.LENGTH_SHORT).show()
                                            }
                                        }
                                    }) { Text("Save page") }

                                    TextButton(onClick = {
                                        if (bookmarked) {
                                            Bookmarks.removeChapter(ctx, chapterId)
                                            bookmarked = false
                                        } else {
                                            val label = chapRes.data?.let { chapterLabel(it) }
                                                ?.takeIf { it.isNotBlank() }
                                                ?: Downloads.title(ctx, source, chapterId).ifBlank { "Chapter ${chapterId.take(8)}" }
                                            Bookmarks.put(ctx, Bookmark(mangaId, chapterId, label, currentPage, source))
                                            bookmarked = true
                                        }
                                        showMenu = false
                                    }) { Text(if (bookmarked) "Remove bookmark" else "Add bookmark") }
                                }

                                Text(
                                    text = "Reading mode",
                                    style = MaterialTheme.typography.titleSmall,
                                    modifier = Modifier.padding(top = 8.dp, bottom = 6.dp),
                                )
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    ModeChip("Standard", mode == MODE_STANDARD, Modifier.weight(1f)) {
                                        mode = MODE_STANDARD
                                        Prefs.setReadMode(ctx, mangaId, MODE_STANDARD)
                                    }
                                    ModeChip("Right-to-left", mode == MODE_RTL, Modifier.weight(1f)) {
                                        mode = MODE_RTL
                                        Prefs.setReadMode(ctx, mangaId, MODE_RTL)
                                    }
                                }
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    ModeChip("Vertical", mode == MODE_VERTICAL, Modifier.weight(1f)) {
                                        mode = MODE_VERTICAL
                                        Prefs.setReadMode(ctx, mangaId, MODE_VERTICAL)
                                    }
                                    ModeChip("Webtoon", mode == MODE_WEBTOON, Modifier.weight(1f)) {
                                        mode = MODE_WEBTOON
                                        Prefs.setReadMode(ctx, mangaId, MODE_WEBTOON)
                                    }
                                }
                                Text(
                                    text = "Standard and Right-to-left are paged modes. Vertical and Webtoon scroll continuously. The choice is remembered for this manga.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )

                                Spacer(Modifier.height(8.dp))
                                MenuSwitch(
                                    title = "Two pages in landscape (beta)",
                                    checked = twoPages,
                                    onCheckedChange = {
                                        twoPages = it
                                        Prefs.setTwoPages(ctx, it)
                                    },
                                )
                                TextButton(onClick = {
                                    val act = ctx.findActivity()
                                    act?.requestedOrientation = if (landscape) {
                                        ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
                                    } else {
                                        ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE
                                    }
                                    showMenu = false
                                }) { Text("Rotate screen") }
                                MenuSwitch(
                                    title = "Automatic scroll",
                                    checked = autoScroll,
                                    onCheckedChange = {
                                        autoScroll = it
                                        Prefs.setAutoScroll(ctx, it)
                                    },
                                )
                                MenuSwitch(
                                    title = "Color correction",
                                    checked = colorFix,
                                    onCheckedChange = {
                                        colorFix = it
                                        Prefs.setColorCorrection(ctx, it)
                                    },
                                )
                                TextButton(onClick = {
                                    showMenu = false
                                    nav.navigate("settings")
                                }) { Text("Settings") }
                                Spacer(Modifier.height(16.dp))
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
private fun ModeChip(label: String, selected: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = { Text(label) },
        modifier = modifier,
        shape = RoundedCornerShape(50),
        colors = FilterChipDefaults.filterChipColors(
            selectedContainerColor = MaterialTheme.colorScheme.primary,
            selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
        ),
    )
}

@Composable
private fun MenuSwitch(title: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(title, modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
fun ChapterSheet(
    nav: NavHostController,
    source: String,
    mangaId: String,
    currentChapterId: String,
    chapters: List<Chapter>,
    onPick: (String) -> Unit,
) {
    var grid by remember { mutableStateOf(false) }
    var onlyBookmarked by remember { mutableStateOf(false) }
    val shown = if (onlyBookmarked) chapters.filter { Bookmarks.has(it.id) } else chapters

    Column(Modifier.fillMaxWidth().padding(12.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = { grid = false }) { Text("List") }
            TextButton(onClick = { grid = true }) { Text("Grid") }
            TextButton(onClick = { onlyBookmarked = !onlyBookmarked }) {
                Text(if (onlyBookmarked) "Bookmarked" else "All chapters")
            }
            Spacer(Modifier.weight(1f))
            Text("${shown.size} chapters", style = MaterialTheme.typography.bodySmall)
        }
        if (shown.isEmpty()) {
            Text(
                text = "No chapters found.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(24.dp),
            )
        } else if (grid) {
            LazyVerticalGrid(
                columns = GridCells.Fixed(2),
                modifier = Modifier.fillMaxWidth().heightIn(max = 480.dp),
            ) {
                items(shown.size) { i ->
                    val c = shown[i]
                    ChapterRow(c, i, c.id == currentChapterId) { onPick(c.id) }
                }
            }
        } else {
            LazyColumn(Modifier.fillMaxWidth().heightIn(max = 480.dp)) {
                items(shown.size) { i ->
                    val c = shown[i]
                    ChapterRow(c, i, c.id == currentChapterId) { onPick(c.id) }
                }
            }
        }
    }
}

@Composable
fun ChapterRow(c: Chapter, index: Int, current: Boolean, onClick: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 8.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (current) {
            Text("▶", color = MaterialTheme.colorScheme.primary)
        } else {
            Spacer(Modifier.width(16.dp))
        }
        Spacer(Modifier.width(8.dp))
        Column(Modifier.weight(1f)) {
            Text(
                text = chapterLabel(c),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = if (current) 1f else 0.8f),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            val date = formatDate(c.publishAt)
            Text(
                text = if (date.isNotBlank()) "#${index + 1} · $date" else "#${index + 1}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
fun LocalReaderScreen(nav: NavHostController, index: Int) {
    val ctx = LocalContext.current
    val book = LocalBooks.books.getOrNull(index)
    val pages by produceState<List<android.graphics.Bitmap>>(initialValue = emptyList(), index) {
        value = withContext(Dispatchers.IO) {
            if (book != null) LocalStore.loadPages(ctx, book) else emptyList()
        }
    }
    var barsVisible by remember { mutableStateOf(true) }
    Box(Modifier.fillMaxSize().background(Color.Black)) {
        if (pages.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
            }
        } else {
            val pager = rememberPagerState(pageCount = { pages.size })
            HorizontalPager(
                beyondViewportPageCount = 1,
                state = pager,
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(Unit) { detectTapGestures(onTap = { barsVisible = !barsVisible }) },
            ) { i ->
                Image(
                    bitmap = pages[i].asImageBitmap(),
                    contentDescription = null,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize(),
                )
            }
            AnimatedVisibility(
                visible = barsVisible,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier.align(Alignment.TopCenter),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.86f), Color.Transparent)),
                        )
                        .statusBarsPadding()
                        .padding(horizontal = 4.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(onClick = { nav.popBackStack() }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = Color.White)
                    }
                    Text(
                        text = book?.name ?: "Local file",
                        style = MaterialTheme.typography.titleSmall,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        text = "${pager.currentPage + 1} / ${pages.size}",
                        style = MaterialTheme.typography.labelMedium,
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 12.dp),
                    )
                }
            }
        }
    }
}
