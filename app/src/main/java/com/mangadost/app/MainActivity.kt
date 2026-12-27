package com.mangadost.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Library.load(applicationContext)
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
    NavHost(navController = nav, startDestination = "home") {
        composable("home") { HomeScreen(nav) }
        composable("search") { SearchScreen(nav) }
        composable("library") { LibraryScreen(nav) }
        composable("local") { LocalScreen(nav) }
        composable("detail/{id}") { entry ->
            DetailScreen(nav, entry.arguments?.getString("id").orEmpty())
        }
        composable("reader/{id}") { entry ->
            ReaderScreen(nav, entry.arguments?.getString("id").orEmpty())
        }
        composable("localreader/{index}") { entry ->
            LocalReaderScreen(nav, entry.arguments?.getString("index")?.toIntOrNull() ?: 0)
        }
    }
}
