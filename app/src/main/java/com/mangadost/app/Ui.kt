package com.mangadost.app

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
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController
import coil.compose.AsyncImage

data class ApiResult<T>(
    val data: T? = null,
    val error: String? = null,
    val loading: Boolean = false,
)

@Composable
fun <T> rememberApi(key: Any?, load: suspend () -> T): ApiResult<T> {
    var result by remember(key) { mutableStateOf(ApiResult<T>(loading = true)) }
    LaunchedEffect(key) {
        result = ApiResult(loading = true)
        result = try {
            ApiResult(data = load())
        } catch (e: Exception) {
            ApiResult(error = e.message ?: "Network error")
        }
    }
    return result
}

@Composable
fun MangaRow(manga: Manga, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AsyncImage(
            model = manga.coverUrl,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.width(64.dp).height(92.dp),
        )
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                text = manga.title,
                style = MaterialTheme.typography.titleMedium,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            val meta = listOfNotNull(
                Sources.label(manga.source),
                manga.year?.toString(),
                manga.status.takeIf { it.isNotBlank() },
            ).joinToString(" - ")
            if (meta.isNotBlank()) {
                Text(text = meta, style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

@Composable
fun MangaList(mangas: List<Manga>, nav: NavHostController, modifier: Modifier = Modifier) {
    LazyColumn(modifier = modifier.fillMaxSize()) {
        items(mangas, key = { it.id }) { m ->
            MangaRow(m) { nav.navigate("detail/${m.source}/${m.id}") }
        }
    }
}

@Composable
fun BottomBar(nav: NavHostController, current: String) {
    NavigationBar {
        val tabs = listOf(
            "history" to "History",
            "favourites" to "Favourites",
            "explore" to "Explore",
            "feed" to "Feed",
        )
        tabs.forEach { (route, label) ->
            NavigationBarItem(
                selected = current == route,
                onClick = {
                    if (current != route) {
                        nav.navigate(route) {
                            popUpTo("history") { inclusive = false }
                            launchSingleTop = true
                        }
                    }
                },
                icon = { Text(label) },
            )
        }
    }
}

@Composable
fun LoadingBox() {
    Box(Modifier.fillMaxSize()) {
        CircularProgressIndicator(Modifier.align(Alignment.Center))
    }
}
