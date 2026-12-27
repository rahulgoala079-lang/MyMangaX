package com.mangadost.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Library.load(applicationContext)
        Bookmarks.load(applicationContext)
        Downloads.load(applicationContext)
        History.load(applicationContext)
        ReadLater.load(applicationContext)
        setContent { MangaDostTheme { MangaDostApp() } }
    }
}

@Composable
fun MangaDostTheme(content: @Composable () -> Unit) {
    val colors = if (isSystemInDarkTheme()) darkColorScheme() else lightColorScheme()
    MaterialTheme(colorScheme = colors, content = content)
}

@Composable
fun MangaDostApp() {
    val nav = rememberNavController()
    NavHost(navController = nav, startDestination = "history") {
        composable("history") { HistoryScreen(nav) }
        composable("favourites") { FavouritesScreen(nav) }
        composable("explore") { ExploreScreen(nav) }
        composable("feed") { FeedScreen(nav) }
        composable("catalog/{source}") { entry ->
            CatalogScreen(nav, entry.arguments?.getString("source").orEmpty())
        }
        composable(
            route = "search?q={q}",
            arguments = listOf(navArgument("q") { defaultValue = "" }),
        ) { entry ->
            SearchScreen(nav, entry.arguments?.getString("q").orEmpty())
        }
        composable("local") { LocalScreen(nav) }
        composable("detail/{source}/{id}") { entry ->
            DetailScreen(
                nav = nav,
                source = entry.arguments?.getString("source").orEmpty(),
                id = entry.arguments?.getString("id").orEmpty(),
            )
        }
        composable("bookmarks") { BookmarksScreen(nav) }
        composable("downloads") { DownloadsScreen(nav) }
        composable("settings") { SettingsScreen(nav) }
        composable(
            route = "reader/{source}/{mangaId}/{chapterId}?page={page}",
            arguments = listOf(
                navArgument("page") { type = NavType.IntType; defaultValue = 0 },
            ),
        ) { entry ->
            ReaderScreen(
                nav = nav,
                source = entry.arguments?.getString("source").orEmpty(),
                mangaId = entry.arguments?.getString("mangaId").orEmpty(),
                chapterId = entry.arguments?.getString("chapterId").orEmpty(),
                initialPage = entry.arguments?.getInt("page") ?: 0,
            )
        }
        composable("localreader/{index}") { entry ->
            LocalReaderScreen(nav, entry.arguments?.getString("index")?.toIntOrNull() ?: 0)
        }
    }
}
