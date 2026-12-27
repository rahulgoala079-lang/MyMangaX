package com.mangadost.app

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController
import coil.compose.AsyncImage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun WebtoonPage(url: String) {
    var ratio by remember(url) { mutableStateOf(0f) }
    AsyncImage(
        model = url,
        contentDescription = null,
        contentScale = ContentScale.FillWidth,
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
fun ReaderScreen(nav: NavHostController, mangaId: String, chapterId: String, initialPage: Int) {
    val ctx = LocalContext.current
    val res = rememberApi("pages-$chapterId") { MangaApi.pages(chapterId) }
    val chapRes = rememberApi("chapter-$chapterId") { MangaApi.chapter(chapterId) }
    var vertical by remember { mutableStateOf(Prefs.readerVertical(ctx)) }
    var currentPage by remember { mutableStateOf(initialPage.coerceAtLeast(0)) }
    var bookmarked by remember { mutableStateOf(Bookmarks.find(chapterId) != null) }

    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        if (res.loading) LoadingBox()
        else if (res.error != null) Text("Error: ${res.error}", Modifier.align(Alignment.Center).padding(24.dp))
        else {
            val pages = res.data
            if (pages == null || pages.files.isEmpty()) {
                Text("Is chapter me koi page nahi", Modifier.align(Alignment.Center))
            } else {
                val lastIndex = pages.files.lastIndex
                if (vertical) {
                    val listState = rememberLazyListState(
                        initialFirstVisibleItemIndex = currentPage.coerceIn(0, lastIndex)
                    )
                    LaunchedEffect(listState) {
                        snapshotFlow { listState.firstVisibleItemIndex }.collect { currentPage = it }
                    }
                    LazyColumn(state = listState, modifier = Modifier.fillMaxSize()) {
                        items(pages.files.size) { index ->
                            WebtoonPage("${pages.baseUrl}/data/${pages.hash}/${pages.files[index]}")
                        }
                    }
                } else {
                    val pager = rememberPagerState(
                        initialPage = currentPage.coerceIn(0, lastIndex),
                        pageCount = { pages.files.size },
                    )
                    LaunchedEffect(pager) {
                        snapshotFlow { pager.currentPage }.collect { currentPage = it }
                    }
                    HorizontalPager(state = pager, modifier = Modifier.fillMaxSize()) { index ->
                        AsyncImage(
                            model = "${pages.baseUrl}/data/${pages.hash}/${pages.files[index]}",
                            contentDescription = null,
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth().padding(8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    TextButton(onClick = { nav.popBackStack() }) { Text("Back") }
                    Text("${currentPage + 1} / ${pages.files.size}")
                    TextButton(onClick = {
                        vertical = !vertical
                        Prefs.setReaderVertical(ctx, vertical)
                    }) { Text(if (vertical) "Webtoon" else "Paged") }
                    TextButton(onClick = {
                        if (bookmarked) {
                            Bookmarks.removeChapter(ctx, chapterId)
                            bookmarked = false
                        } else {
                            val label = chapRes.data?.let { chapterLabel(it) } ?: "Chapter ${chapterId.take(8)}"
                            Bookmarks.put(ctx, Bookmark(mangaId, chapterId, label, currentPage))
                            bookmarked = true
                        }
                    }) { Text(if (bookmarked) "★ Bookmarked" else "☆ Bookmark") }
                }
            }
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
