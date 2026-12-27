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
)

object Prefs {
    private const val NAME = "prefs"

    fun readerVertical(ctx: Context): Boolean =
        ctx.getSharedPreferences(NAME, Context.MODE_PRIVATE).getBoolean("reader_vertical", true)

    fun setReaderVertical(ctx: Context, vertical: Boolean) {
        ctx.getSharedPreferences(NAME, Context.MODE_PRIVATE).edit().putBoolean("reader_vertical", vertical).apply()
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
            arr.put(o)
        }
        ctx.getSharedPreferences("bookmarks", Context.MODE_PRIVATE).edit().putString("items", arr.toString()).apply()
    }
}
