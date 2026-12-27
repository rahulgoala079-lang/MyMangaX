package com.mangadost.app

import android.app.Activity
import android.content.ContentValues
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.ActivityInfo
import android.content.res.Configuration
import android.graphics.Bitmap
import android.os.Build
import android.provider.MediaStore
import android.widget.Toast
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.VerticalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController
import coil.compose.AsyncImage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.text.SimpleDateFormat
import java.util.Locale
import kotlin.math.roundToInt

private const val MODE_STANDARD = "standard"
private const val MODE_RTL = "rtl"
private const val MODE_VERTICAL = "vertical"
private const val MODE_WEBTOON = "webtoon"

fun readerColorFilter(enabled: Boolean): ColorFilter? {
    if (!enabled) return null
    val matrix = floatArrayOf(
        1.10f, 0f, 0f, 0f, 8f,
        0f, 1.05f, 0f, 0f, 4f,
        0f, 0f, 1.00f, 0f, 0f,
        0f, 0f, 0f, 1f, 0f,
    )
    return ColorFilter.colorMatrix(ColorMatrix(matrix))
}

fun Context.findActivity(): Activity? {
    var c: Context = this
    while (c is ContextWrapper) {
        if (c is Activity) return c
        c = c.baseContext
    }
    return null
}

fun formatDate(iso: String): String {
    if (iso.length < 10) return ""
    return try {
        val d = SimpleDateFormat("yyyy-MM-dd", Locale.US).parse(iso.substring(0, 10))
        if (d != null) SimpleDateFormat("dd MMM yyyy", Locale.US).format(d) else ""
    } catch (e: Exception) {
        ""
    }
}

suspend fun savePage(ctx: Context, url: String): String = withContext(Dispatchers.IO) {
    val client = OkHttpClient()
    val request = Request.Builder().url(url).header("User-Agent", "MangaDost/1.0 (Android)").build()
    val bytes = client.newCall(request).execute().use { r ->
        if (!r.isSuccessful) throw RuntimeException("HTTP ${r.code}")
        r.body?.bytes() ?: throw RuntimeException("empty body")
    }
    val name = "mangadost_${System.currentTimeMillis()}.jpg"
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        val values = ContentValues()
        values.put(MediaStore.Images.Media.DISPLAY_NAME, name)
        values.put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
        values.put(MediaStore.Images.Media.RELATIVE_PATH, "Pictures/MangaDost")
        val uri = ctx.contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
            ?: throw RuntimeException("insert failed")
        ctx.contentResolver.openOutputStream(uri)?.use { it.write(bytes) } ?: throw RuntimeException("open failed")
        "Page saved: Pictures/MangaDost/$name"
    } else {
        val dir = ctx.getExternalFilesDir(android.os.Environment.DIRECTORY_PICTURES) ?: ctx.filesDir
        val file = java.io.File(dir, name)
        file.writeBytes(bytes)
        "Page saved: ${file.absolutePath}"
    }
}

@Composable
fun WebtoonPage(url: String, filter: ColorFilter?) {
    var ratio by remember(url) { mutableStateOf(0f) }
    AsyncImage(
        model = url,
        contentDescription = null,
        contentScale = ContentScale.FillWidth,
        colorFilter = filter,
        modifier = if (ratio > 0f) {
            Modifier.fillMaxWidth().aspectRatio(ratio)
        } else {
            Modifier.fillMaxWidth().height(320.dp)
        },
        onSuccess = { s ->
            val d = s.result.drawable
            if (d.intrinsicWidth > 0 && d.intrinsicHeight > 0) {
                ratio = d.intrinsicWidth.toFloat() / d.intrinsicHeight.toFloat()
            }
        },
    )
}

@Composable
fun PageImage(url: String, modifier: Modifier, filter: ColorFilter?) {
    AsyncImage(
        model = url,
        contentDescription = null,
        contentScale = ContentScale.Fit,
        colorFilter = filter,
        modifier = modifier,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReaderScreen(nav: NavHostController, source: String, mangaId: String, chapterId: String, initialPage: Int) {
    val ctx = LocalContext.current
    val res = rememberApi("pages-$source-$chapterId") {
        val local = Downloads.localPages(ctx, source, chapterId)
        if (local != null) ChapterPages(local) else MangaApi.pages(source, chapterId)
    }
    val chapRes = rememberApi("chapter-$source-$chapterId") { MangaApi.chapter(source, chapterId) }
    val mangaRes = rememberApi("manga-$source-$mangaId") { MangaApi.manga(source, mangaId) }
    val chaptersRes = rememberApi("chapters-$source-$mangaId") { MangaApi.chapters(source, mangaId) }

    var mode by remember { mutableStateOf(Prefs.readMode(ctx, mangaId)) }
    var autoScroll by remember { mutableStateOf(Prefs.autoScroll(ctx)) }
    var twoPages by remember { mutableStateOf(Prefs.twoPages(ctx)) }
    var colorFix by remember { mutableStateOf(Prefs.colorCorrection(ctx)) }
    var currentPage by remember { mutableStateOf(initialPage.coerceAtLeast(0)) }
    var showMenu by remember { mutableStateOf(false) }
    var showChapters by remember { mutableStateOf(false) }
    var bookmarked by remember { mutableStateOf(Bookmarks.has(chapterId)) }
    var seek by remember { mutableStateOf<Float?>(null) }

    val landscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE
    val spread = twoPages && landscape && (mode == MODE_STANDARD || mode == MODE_RTL)
    val scope = rememberCoroutineScope()
    val filter = readerColorFilter(colorFix)

    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        if (res.loading) LoadingBox()
        else if (res.error != null) Text("Error: ${res.error}", Modifier.align(Alignment.Center).padding(24.dp))
        else {
            val pages = res.data
            if (pages == null || pages.urls.isEmpty()) {
                Text("Is chapter me koi page nahi", Modifier.align(Alignment.Center))
            } else {
                val files = pages.urls
                val count = files.size
                val pageUrl: (Int) -> String = { i -> files[i] }

                LaunchedEffect(currentPage, chapterId) {
                    val m = mangaRes.data ?: return@LaunchedEffect
                    val label = chapRes.data?.let { chapterLabel(it) } ?: ""
                    History.touch(ctx, m, chapterId, label, currentPage, count)
                }

                val pager = rememberPagerState(
                    initialPage = (currentPage / (if (spread) 2 else 1)).coerceIn(0, maxOf(0, (if (spread) (count + 1) / 2 else count) - 1)),
                    pageCount = { if (spread) (count + 1) / 2 else count },
                )
                val vPager = rememberPagerState(
                    initialPage = currentPage.coerceIn(0, count - 1),
                    pageCount = { count },
                )
                val listState = rememberLazyListState(
                    initialFirstVisibleItemIndex = currentPage.coerceIn(0, count - 1)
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
                        LazyColumn(state = listState, modifier = Modifier.fillMaxSize()) {
                            items(count) { index ->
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
                        VerticalPager(state = vPager, modifier = Modifier.fillMaxSize()) { index ->
                            PageImage(pageUrl(index), Modifier.fillMaxSize(), filter)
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
                        HorizontalPager(state = pager, reverseLayout = rtl, modifier = Modifier.fillMaxSize()) { index ->
                            if (spread) {
                                val first = index * 2
                                Row(Modifier.fillMaxSize()) {
                                    PageImage(pageUrl(first), Modifier.weight(1f).fillMaxSize(), filter)
                                    if (first + 1 < count) {
                                        PageImage(pageUrl(first + 1), Modifier.weight(1f).fillMaxSize(), filter)
                                    }
                                }
                            } else {
                                PageImage(pageUrl(index), Modifier.fillMaxSize(), filter)
                            }
                        }
                    }
                }

                // Top bar: back + manga title + chapter
                Row(
                    modifier = Modifier.fillMaxWidth().padding(4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    TextButton(onClick = { nav.popBackStack() }) { Text("←") }
                    Column(Modifier.weight(1f)) {
                        Text(
                            text = mangaRes.data?.title ?: "",
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = chapRes.data?.let { chapterLabel(it) } ?: "",
                            style = MaterialTheme.typography.bodySmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }

                // Bottom bar: prev | slider | next | chapters | menu
                Row(
                    modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(horizontal = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    TextButton(onClick = { scope.launch { scrollToPage(currentPage - 1) } }) { Text("|<") }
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
                    TextButton(onClick = { scope.launch { scrollToPage(currentPage + 1) } }) { Text(">|") }
                    TextButton(onClick = { showChapters = true }) { Text("☰") }
                    TextButton(onClick = { showMenu = true }) { Text("⋮") }
                }

                if (showChapters) {
                    ModalBottomSheet(onDismissRequest = { showChapters = false }) {
                        ChapterSheet(
                            nav = nav,
                            source = source,
                            mangaId = mangaId,
                            currentChapterId = chapterId,
                            chapters = chaptersRes.data ?: emptyList(),
                            onPick = { id ->
                                showChapters = false
                                nav.navigate("reader/$source/$mangaId/$id") {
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
                            Spacer(Modifier.height(8.dp))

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

                            Spacer(Modifier.height(8.dp))
                            Text("Read mode", style = MaterialTheme.typography.titleSmall)
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                FilterChip(
                                    selected = mode == MODE_STANDARD,
                                    onClick = { mode = MODE_STANDARD; Prefs.setReadMode(ctx, mangaId, MODE_STANDARD) },
                                    label = { Text("Standard") },
                                    modifier = Modifier.weight(1f),
                                )
                                FilterChip(
                                    selected = mode == MODE_RTL,
                                    onClick = { mode = MODE_RTL; Prefs.setReadMode(ctx, mangaId, MODE_RTL) },
                                    label = { Text("Right-to-left") },
                                    modifier = Modifier.weight(1f),
                                )
                            }
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                FilterChip(
                                    selected = mode == MODE_VERTICAL,
                                    onClick = { mode = MODE_VERTICAL; Prefs.setReadMode(ctx, mangaId, MODE_VERTICAL) },
                                    label = { Text("Vertical") },
                                    modifier = Modifier.weight(1f),
                                )
                                FilterChip(
                                    selected = mode == MODE_WEBTOON,
                                    onClick = { mode = MODE_WEBTOON; Prefs.setReadMode(ctx, mangaId, MODE_WEBTOON) },
                                    label = { Text("Webtoon") },
                                    modifier = Modifier.weight(1f),
                                )
                            }
                            Text(
                                "The chosen configuration will be remembered for this manga",
                                style = MaterialTheme.typography.bodySmall,
                            )
                            Spacer(Modifier.height(8.dp))

                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text("Use two pages layout on landscape orientation (beta)", Modifier.weight(1f))
                                Switch(checked = twoPages, onCheckedChange = {
                                    twoPages = it
                                    Prefs.setTwoPages(ctx, it)
                                })
                            }
                            TextButton(onClick = {
                                val act = ctx.findActivity()
                                act?.requestedOrientation = if (landscape) {
                                    ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
                                } else {
                                    ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE
                                }
                                showMenu = false
                            }) { Text("Rotate screen") }

                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text("Automatic scroll", Modifier.weight(1f))
                                Switch(checked = autoScroll, onCheckedChange = {
                                    autoScroll = it
                                    Prefs.setAutoScroll(ctx, it)
                                })
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text("Color correction", Modifier.weight(1f))
                                Switch(checked = colorFix, onCheckedChange = {
                                    colorFix = it
                                    Prefs.setColorCorrection(ctx, it)
                                })
                            }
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
                Text(if (onlyBookmarked) "★ Bookmarked" else "☆ Bookmarks")
            }
            Spacer(Modifier.weight(1f))
            Text("${shown.size} chapters", style = MaterialTheme.typography.bodySmall)
        }
        if (shown.isEmpty()) {
            Text("Koi chapter nahi mila", Modifier.padding(24.dp))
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
            Text("▶", color = Color(0xFF4CAF50))
        } else {
            Spacer(Modifier.width(16.dp))
        }
        Spacer(Modifier.width(8.dp))
        Column(Modifier.weight(1f)) {
            Text(chapterLabel(c), style = MaterialTheme.typography.bodyLarge, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text("#${index + 1} · ${formatDate(c.publishAt)}", style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
fun LocalReaderScreen(nav: NavHostController, index: Int) {
    val ctx = LocalContext.current
    val book = LocalBooks.books.getOrNull(index)
    val pages by produceState<List<Bitmap>>(initialValue = emptyList(), index) {
        value = withContext(Dispatchers.IO) {
            if (book != null) LocalStore.loadPages(ctx, book) else emptyList()
        }
    }
    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        if (pages.isEmpty()) {
            LoadingBox()
        } else {
            val pager = rememberPagerState(pageCount = { pages.size })
            HorizontalPager(state = pager, modifier = Modifier.fillMaxSize()) { i ->
                Image(
                    bitmap = pages[i].asImageBitmap(),
                    contentDescription = null,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize(),
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth().padding(8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                TextButton(onClick = { nav.popBackStack() }) { Text("Back") }
                Text("${pager.currentPage + 1} / ${pages.size}", modifier = Modifier.padding(top = 12.dp))
            }
        }
    }
}
