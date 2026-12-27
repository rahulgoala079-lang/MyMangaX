package com.mangadost.app

import android.content.Context
import androidx.compose.runtime.mutableStateListOf
import org.json.JSONArray
import org.json.JSONObject

data class HistoryEntry(
    val manga: Manga,
    val chapterId: String,
    val chapterLabel: String,
    val page: Int,
    val total: Int,
    val updatedAt: Long,
)

object History {
    val items = mutableStateListOf<HistoryEntry>()
    private var loaded = false

    fun load(ctx: Context) {
        if (loaded) return
        loaded = true
        items.clear()
        items.addAll(read(ctx))
    }

    fun find(source: String, mangaId: String): HistoryEntry? =
        items.firstOrNull { it.manga.source == source && it.manga.id == mangaId }

    fun touch(ctx: Context, manga: Manga, chapterId: String, label: String, page: Int, total: Int) {
        items.removeAll { it.manga.source == manga.source && it.manga.id == manga.id }
        items.add(0, HistoryEntry(manga, chapterId, label, page, total, System.currentTimeMillis()))
        persist(ctx)
    }

    fun percent(e: HistoryEntry): Int {
        if (e.total <= 0) return 0
        return (((e.page + 1) * 100) / e.total).coerceIn(0, 100)
    }

    private fun read(ctx: Context): List<HistoryEntry> {
        val out = ArrayList<HistoryEntry>()
        val raw = ctx.getSharedPreferences("history", Context.MODE_PRIVATE).getString("items", "[]") ?: "[]"
        try {
            val arr = JSONArray(raw)
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                out.add(
                    HistoryEntry(
                        manga = mangaFromJson(o.getJSONObject("manga")),
                        chapterId = o.optString("chapterId"),
                        chapterLabel = o.optString("chapterLabel"),
                        page = o.optInt("page"),
                        total = o.optInt("total"),
                        updatedAt = o.optLong("updatedAt"),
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
        for (e in items) {
            val o = JSONObject()
            o.put("manga", mangaToJson(e.manga))
            o.put("chapterId", e.chapterId)
            o.put("chapterLabel", e.chapterLabel)
            o.put("page", e.page)
            o.put("total", e.total)
            o.put("updatedAt", e.updatedAt)
            arr.put(o)
        }
        ctx.getSharedPreferences("history", Context.MODE_PRIVATE).edit().putString("items", arr.toString()).apply()
    }
}
