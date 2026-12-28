package com.mangadost.app

import android.app.Activity
import android.content.ContentValues
import android.content.Context
import android.content.ContextWrapper
import android.os.Build
import android.provider.MediaStore
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.text.SimpleDateFormat
import java.util.Locale

fun chapterLabel(c: Chapter): String {
    val num = if (c.chapter.isNotBlank() && c.chapter != "0") "Ch. ${c.chapter}" else ""
    val label = listOf(num, c.title).filter { it.isNotBlank() }.joinToString(" · ")
    return label.ifBlank { "Chapter" }
}

/** Short chapter name, e.g. "Ch. 12", used on buttons and badges. */
fun chapterShort(c: Chapter): String =
    if (c.chapter.isNotBlank() && c.chapter != "0") "Ch. ${c.chapter}" else c.title.ifBlank { "this chapter" }

fun formatDate(iso: String): String {
    if (iso.length < 10) return ""
    return try {
        val d = SimpleDateFormat("yyyy-MM-dd", Locale.US).parse(iso.substring(0, 10))
        if (d != null) SimpleDateFormat("dd MMM yyyy", Locale.US).format(d) else ""
    } catch (e: Exception) {
        ""
    }
}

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

suspend fun savePage(ctx: Context, url: String): String = withContext(Dispatchers.IO) {
    val client = OkHttpClient()
    val request = Request.Builder().url(url).header("User-Agent", "MangaDost/2.0 (Android)").build()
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
        "Page saved to Pictures/MangaDost/$name"
    } else {
        val dir = ctx.getExternalFilesDir(android.os.Environment.DIRECTORY_PICTURES) ?: ctx.filesDir
        val file = java.io.File(dir, name)
        file.writeBytes(bytes)
        "Page saved to ${file.absolutePath}"
    }
}


/** Referer header for image requests: https://atsu.moe/ for Atsu hosts, empty for everything else. */
fun refererFor(url: String?): String {
    if (url.isNullOrBlank()) return ""
    return try {
        val host = (java.net.URI(url).host ?: "").lowercase()
        if (host.contains("atsu")) "https://atsu.moe/" else ""
    } catch (e: Exception) {
        ""
    }
}


/**
 * Normalises an image URL scraped from any source: trims it, turns `//host/...` into `https://host/...`,
 * resolves `/path` against [base], and rewrites the retired Atsu host to cdn.atsu.moe.
 */
fun sanitizeImageUrl(raw: String?, base: String): String? {
    val u = raw?.trim().orEmpty()
    if (u.isEmpty()) return null
    val b = base.trimEnd('/')
    var full = when {
        u.startsWith("http://") || u.startsWith("https://") -> u
        u.startsWith("//") -> "https:$u"
        u.startsWith("/") -> "$b$u"
        else -> "$b/$u"
    }
    if (full.contains("//atsu.moe/")) full = full.replace("//atsu.moe/", "//cdn.atsu.moe/")
    return full
}


/** Remembers cover URLs seen in lists so the details screen can fall back to them. */
object CoverCache {
    private val map = HashMap<String, String>()

    private fun key(source: String, id: String): String = "$source|$id"

    fun put(source: String, id: String, url: String?) {
        if (!url.isNullOrBlank()) map[key(source, id)] = url
    }

    fun get(source: String, id: String): String? = map[key(source, id)]
}


/**
 * Referer for chapter page images: the chapter's own page URL for HTML sources (set by ReaderScreen),
 * because some CDNs reject image requests without the chapter page as Referer.
 */
object PageReferer {
    @Volatile
    var current: String? = null
}


/** Reader-wide flags set by the details screen before navigating to the reader. */
object ReaderFlags {
    /** Incognito reading: do not record history / progress. */
    @Volatile
    var incognito: Boolean = false
}

/** Bumped when the WebView captcha solver closes, so the screen that opened it can retry. */
object VerifyState {
    var counter by mutableIntStateOf(0)
}


private val errorUrlRegex = Regex("URL=\\[([^\\]]+)]")

/** True when an error text looks like a Cloudflare / captcha block (403, 503, challenge HTML). */
fun isCaptchaError(error: String?): Boolean {
    if (error == null) return false
    return error.contains("403") || error.contains("503") ||
        error.contains("Cloudflare", true) || error.contains("blocked", true) ||
        error.contains("captcha", true)
}

/** Extracts the source URL from a kotatsu-parsers "Status=403, URL=[...]" error message. */
fun blockedUrlFromError(error: String?): String? {
    if (error == null) return null
    return errorUrlRegex.find(error)?.groupValues?.getOrNull(1)?.trim()?.takeIf { it.startsWith("http") }
}
