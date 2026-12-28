package com.mangadost.app

import android.content.Context
import androidx.compose.runtime.mutableStateListOf
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.io.File
import java.util.concurrent.TimeUnit

data class DownloadItem(
    val chapterId: String,
    val mangaId: String,
    val source: String,
    val title: String,
    val state: String,
    val progress: Int = 0,
    val total: Int = 0,
)

object Downloads {
    val items = mutableStateListOf<DownloadItem>()
    private var loaded = false

    private val client = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .build()

    private fun root(ctx: Context) = File(ctx.filesDir, "downloads")

    private fun dir(ctx: Context, source: String, chapterId: String) = File(root(ctx), "${source}_$chapterId")

    fun load(ctx: Context) {
        if (loaded) return
        loaded = true
        items.clear()
        val dirs = root(ctx).listFiles() ?: return
        for (d in dirs) {
            val meta = File(d, "meta.json")
            if (!meta.exists()) continue
            try {
                val o = JSONObject(meta.readText())
                val pages = o.optInt("pages")
                items.add(
                    DownloadItem(
                        chapterId = o.optString("chapterId"),
                        mangaId = o.optString("mangaId"),
                        source = o.optString("source").ifBlank { Sources.MANGADEX },
                        title = o.optString("title"),
                        state = "done",
                        progress = pages,
                        total = pages,
                    )
                )
            } catch (e: Exception) {
                // skip broken folder
            }
        }
    }

    fun isDownloaded(chapterId: String): Boolean = items.any { it.chapterId == chapterId && it.state == "done" }

    fun state(chapterId: String): DownloadItem? = items.firstOrNull { it.chapterId == chapterId }

    fun localPages(ctx: Context, source: String, chapterId: String): List<String>? {
        val dir = dir(ctx, source, chapterId)
        val meta = File(dir, "meta.json")
        if (!meta.exists()) return null
        return try {
            val n = JSONObject(meta.readText()).optInt("pages")
            val urls = ArrayList<String>()
            for (i in 0 until n) {
                val f = File(dir, "$i.jpg")
                if (f.exists()) urls.add("file://${f.absolutePath}")
            }
            if (urls.isEmpty()) null else urls
        } catch (e: Exception) {
            null
        }
    }

    fun title(ctx: Context, source: String, chapterId: String): String {
        val meta = File(dir(ctx, source, chapterId), "meta.json")
        if (!meta.exists()) return ""
        return try {
            JSONObject(meta.readText()).optString("title")
        } catch (e: Exception) {
            ""
        }
    }

    fun remove(ctx: Context, chapterId: String) {
        items.removeAll { it.chapterId == chapterId }
        val dirs = root(ctx).listFiles() ?: return
        for (d in dirs) {
            if (d.name.endsWith("_$chapterId")) d.deleteRecursively()
        }
    }

    private val downloadScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    /** Fire-and-forget download used by the background worker when Auto-Download is on. */
    fun enqueueChapter(ctx: Context, source: String, mangaId: String, chapter: Chapter) {
        if (Prefs.bool(ctx, "updates_wifi_only", true) && !Updates.isOnWifi(ctx)) return
        if (isDownloaded(chapter.id)) return
        downloadScope.launch { download(ctx, source, mangaId, chapter) }
    }

    suspend fun download(ctx: Context, source: String, mangaId: String, chapter: Chapter) {
        val existing = items.indexOfFirst { it.chapterId == chapter.id }
        if (existing >= 0 && (items[existing].state == "downloading" || items[existing].state == "done")) return
        val item = DownloadItem(chapter.id, mangaId, source, chapterLabel(chapter), "downloading", 0, 0)
        if (existing >= 0) items[existing] = item else items.add(item)
        try {
            val pages = withContext(Dispatchers.IO) { MangaApi.pages(source, chapter.id) }
            val total = pages.urls.size
            val dir = dir(ctx, source, chapter.id)
            dir.mkdirs()
            var done = 0
            for ((i, url) in pages.urls.withIndex()) {
                val bytes = withContext(Dispatchers.IO) { httpBytes(url) }
                withContext(Dispatchers.IO) { File(dir, "$i.jpg").writeBytes(bytes) }
                done++
                val j = items.indexOfFirst { it.chapterId == chapter.id }
                if (j >= 0) items[j] = items[j].copy(progress = done, total = total)
            }
            val meta = JSONObject()
                .put("chapterId", chapter.id)
                .put("mangaId", mangaId)
                .put("source", source)
                .put("title", chapterLabel(chapter))
                .put("pages", total)
            withContext(Dispatchers.IO) { File(dir, "meta.json").writeText(meta.toString()) }
            val j = items.indexOfFirst { it.chapterId == chapter.id }
            if (j >= 0) items[j] = items[j].copy(state = "done", progress = total, total = total)
        } catch (e: Exception) {
            val j = items.indexOfFirst { it.chapterId == chapter.id }
            if (j >= 0) items[j] = items[j].copy(state = "failed")
        }
    }

    private fun httpBytes(url: String): ByteArray {
        val request = Request.Builder().url(url).header("User-Agent", "MangaDost/1.0 (Android)").build()
        return client.newCall(request).execute().use { r ->
            if (!r.isSuccessful) throw RuntimeException("HTTP ${r.code}")
            r.body?.bytes() ?: throw RuntimeException("empty body")
        }
    }
}
