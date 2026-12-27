package com.mangadost.app

import android.content.Context
import androidx.compose.runtime.mutableStateListOf
import org.json.JSONArray
import org.json.JSONObject

data class Bookmark(
    val mangaId: String,
    val chapterId: String,
    val label: String,
    val page: Int,
    val source: String = Sources.MANGADEX,
)

object Prefs {
    private const val NAME = "prefs"

    private fun sp(ctx: Context) = ctx.getSharedPreferences(NAME, Context.MODE_PRIVATE)

    fun theme(ctx: Context): String = sp(ctx).getString("theme", "dark") ?: "dark"

    fun setTheme(ctx: Context, value: String) {
        sp(ctx).edit().putString("theme", value).apply()
    }

    fun source(ctx: Context): String = sp(ctx).getString("source", Sources.MANGADEX) ?: Sources.MANGADEX

    fun setSource(ctx: Context, source: String) {
        sp(ctx).edit().putString("source", source).apply()
    }

    fun readMode(ctx: Context, mangaId: String): String = sp(ctx).getString("mode_$mangaId", "standard") ?: "standard"

    fun setReadMode(ctx: Context, mangaId: String, mode: String) {
        sp(ctx).edit().putString("mode_$mangaId", mode).apply()
    }

    fun autoScroll(ctx: Context): Boolean = sp(ctx).getBoolean("auto_scroll", false)

    fun setAutoScroll(ctx: Context, value: Boolean) {
        sp(ctx).edit().putBoolean("auto_scroll", value).apply()
    }

    fun twoPages(ctx: Context): Boolean = sp(ctx).getBoolean("two_pages", false)

    fun setTwoPages(ctx: Context, value: Boolean) {
        sp(ctx).edit().putBoolean("two_pages", value).apply()
    }

    fun colorCorrection(ctx: Context): Boolean = sp(ctx).getBoolean("color_correction", false)

    fun setColorCorrection(ctx: Context, value: Boolean) {
        sp(ctx).edit().putBoolean("color_correction", value).apply()
    }

    // Generic preference accessors used by the Settings sub-screens.
    fun bool(ctx: Context, key: String, def: Boolean = false): Boolean = sp(ctx).getBoolean(key, def)

    fun setBool(ctx: Context, key: String, value: Boolean) {
        sp(ctx).edit().putBoolean(key, value).apply()
    }

    fun str(ctx: Context, key: String, def: String = ""): String = sp(ctx).getString(key, def) ?: def

    fun setStr(ctx: Context, key: String, value: String) {
        sp(ctx).edit().putString(key, value).apply()
    }
}

object Bookmarks {
    val items = mutableStateListOf<Bookmark>()
    private var loaded = false

    fun load(ctx: Context) {
        if (loaded) return
        loaded = true
        items.clear()
        items.addAll(read(ctx))
    }

    fun find(chapterId: String): Bookmark? = items.firstOrNull { it.chapterId == chapterId }

    fun has(chapterId: String): Boolean = items.any { it.chapterId == chapterId }

    fun put(ctx: Context, bookmark: Bookmark) {
        items.removeAll { it.chapterId == bookmark.chapterId }
        items.add(0, bookmark)
        persist(ctx)
    }

    fun removeChapter(ctx: Context, chapterId: String) {
        items.removeAll { it.chapterId == chapterId }
        persist(ctx)
    }

    private fun read(ctx: Context): List<Bookmark> {
        val out = ArrayList<Bookmark>()
        val raw = ctx.getSharedPreferences("bookmarks", Context.MODE_PRIVATE).getString("items", "[]") ?: "[]"
        try {
            val arr = JSONArray(raw)
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                out.add(
                    Bookmark(
                        mangaId = o.optString("mangaId"),
                        chapterId = o.getString("chapterId"),
                        label = o.optString("label"),
                        page = o.optInt("page"),
                        source = o.optString("source").ifBlank { Sources.MANGADEX },
                    )
                )
            }
        } catch (e: Exception) {
            out.clear()
        }
        return out
    }

    private fun persist(ctx: Context) {
        val arr = JSONArray()
        for (b in items) {
            val o = JSONObject()
            o.put("mangaId", b.mangaId)
            o.put("chapterId", b.chapterId)
            o.put("label", b.label)
            o.put("page", b.page)
            o.put("source", b.source)
            arr.put(o)
        }
        ctx.getSharedPreferences("bookmarks", Context.MODE_PRIVATE).edit().putString("items", arr.toString()).apply()
    }
}
