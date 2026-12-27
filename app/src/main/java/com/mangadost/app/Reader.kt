package com.mangadost.app

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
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
fun ReaderScreen(nav: NavHostController, chapterId: String) {
    val res = rememberApi("pages-$chapterId") { MangaApi.pages(chapterId) }
    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        if (res.loading) LoadingBox()
        else if (res.error != null) Text("Error: ${res.error}", Modifier.align(Alignment.Center).padding(24.dp))
        else {
            val pages = res.data
            if (pages != null && pages.files.isNotEmpty()) {
                val pager = rememberPagerState(pageCount = { pages.files.size })
                HorizontalPager(state = pager, modifier = Modifier.fillMaxSize()) { index ->
                    val url = "${pages.baseUrl}/data/${pages.hash}/${pages.files[index]}"
                    AsyncImage(
                        model = url,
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
                    Text("${pager.currentPage + 1} / ${pages.files.size}", modifier = Modifier.padding(top = 12.dp))
                }
            } else {
                Text("Is chapter me koi page nahi", Modifier.align(Alignment.Center))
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
