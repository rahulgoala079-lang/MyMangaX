package com.mangadost.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.Composable
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.mangadost.app.ui.screens.BookmarksScreen
import com.mangadost.app.ui.screens.DetailScreen
import com.mangadost.app.ui.screens.DownloadsScreen
import com.mangadost.app.ui.screens.ExploreScreen
import com.mangadost.app.ui.screens.HistoryScreen
import com.mangadost.app.ui.screens.LibraryScreen
import com.mangadost.app.ui.screens.LocalReaderScreen
import com.mangadost.app.ui.screens.LocalScreen
import com.mangadost.app.ui.screens.ReaderScreen
import com.mangadost.app.ui.screens.SearchScreen
import com.mangadost.app.ui.screens.SettingsScreen
import com.mangadost.app.ui.screens.SourcesScreen
import com.mangadost.app.ui.screens.WebVerifyScreen
import com.mangadost.app.ui.screens.ManageSourcesScreen
import com.mangadost.app.ui.screens.SourcesCatalogScreen
import com.mangadost.app.ui.screens.AppearanceSettingsScreen
import com.mangadost.app.ui.screens.BackupSettingsScreen
import com.mangadost.app.ui.screens.DebugSettingsScreen
import com.mangadost.app.ui.screens.DownloadSettingsScreen
import com.mangadost.app.ui.screens.MangaSourcesSettingsScreen
import com.mangadost.app.ui.screens.ReaderSettingsScreen
import com.mangadost.app.ui.screens.ServicesSettingsScreen
import com.mangadost.app.ui.screens.StorageNetworkSettingsScreen
import com.mangadost.app.ui.screens.UpdatesSettingsScreen
import com.mangadost.app.ui.screens.UpdatesLogScreen
import com.mangadost.app.ui.screens.AboutSettingsScreen
import com.mangadost.app.ui.screens.UpdatesScreen
import com.mangadost.app.ui.theme.MangaDostTheme
import com.mangadost.app.ui.theme.ThemeState

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Library.load(applicationContext)
        Bookmarks.load(applicationContext)
        Downloads.load(applicationContext)
        History.load(applicationContext)
        ReadLater.load(applicationContext)
        KotatsuSources.load(applicationContext)
        Nsfw.load(applicationContext)
        Updates.syncWorker(applicationContext)
        ThemeState.mode = Prefs.theme(applicationContext)
        setContent { MangaDostTheme { MangaDostRoot() } }
    }
}

@Composable
fun MangaDostRoot() {
    val ctx = androidx.compose.ui.platform.LocalContext.current
    androidx.compose.runtime.LaunchedEffect(Unit) {
        try {
            if (Prefs.bool(ctx, "check_updates", true)) {
                val last = Prefs.str(ctx, "updates_last_check", "").toLongOrNull() ?: 0L
                if (System.currentTimeMillis() - last > Updates.frequencyMillis(ctx)) {
                    Updates.checkNow(ctx)
                }
            }
        } catch (e: Exception) {
            // background check must never crash the app
        }
    }
    val nav = rememberNavController()
    NavHost(navController = nav, startDestination = "explore") {
        composable("explore") { ExploreScreen(nav) }
        composable("library") { LibraryScreen(nav) }
        composable("history") { HistoryScreen(nav) }
        composable("settings") { SettingsScreen(nav) }
        composable("updates") { UpdatesScreen(nav) }
        composable("sources") { SourcesScreen(nav) }
        composable("settings/appearance") { AppearanceSettingsScreen(nav) }
        composable("settings/sources") { MangaSourcesSettingsScreen(nav) }
        composable("settings/reader") { ReaderSettingsScreen(nav) }
        composable("settings/storage") { StorageNetworkSettingsScreen(nav) }
        composable("settings/downloads") { DownloadSettingsScreen(nav) }
        composable("settings/updates") { UpdatesSettingsScreen(nav) }
        composable("settings/services") { ServicesSettingsScreen(nav) }
        composable("settings/backup") { BackupSettingsScreen(nav) }
        composable("settings/about") { AboutSettingsScreen(nav) }
        composable("settings/debug") { DebugSettingsScreen(nav) }
        composable("settings/manage-sources") { ManageSourcesScreen(nav) }
        composable("settings/sources-catalog") { SourcesCatalogScreen(nav) }
        composable("settings/updates-log") { UpdatesLogScreen(nav) }
        composable("local") { LocalScreen(nav) }
        composable("bookmarks") { BookmarksScreen(nav) }
        composable("downloads") { DownloadsScreen(nav) }
        composable(
            route = "search?q={q}",
            arguments = listOf(navArgument("q") { defaultValue = "" }),
        ) { entry ->
            SearchScreen(nav, entry.arguments?.getString("q").orEmpty())
        }
        composable("detail/{source}/{id}") { entry ->
            DetailScreen(
                nav = nav,
                source = entry.arguments?.getString("source").orEmpty(),
                id = entry.arguments?.getString("id").orEmpty(),
            )
        }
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
        composable("verify/{url}") { entry ->
            val raw = entry.arguments?.getString("url").orEmpty()
            val decoded = try {
                java.net.URLDecoder.decode(raw, "UTF-8")
            } catch (e: Exception) {
                raw
            }
            WebVerifyScreen(nav, decoded)
        }
    }
}
