package com.mangadost.app

import android.content.Context
import androidx.compose.runtime.mutableStateListOf
import org.json.JSONArray
import org.json.JSONObject

object Library {
    val items = mutableStateListOf<Manga>()
    private var loaded = false

    fun load(ctx: Context) {
        if (loaded) return
        loaded = true
        items.clear()
        items.addAll(read(ctx))
    }

    fun isSaved(id: String): Boolean = items.any { it.id == id }

    fun toggle(ctx: Context, manga: Manga) {
        val idx = items.indexOfFirst { it.id == manga.id && it.source == manga.source }
        if (idx >= 0) items.removeAt(idx) else items.add(0, manga)
        persist(ctx)
    }

    private fun read(ctx: Context): List<Manga> {
        val out = ArrayList<Manga>()
        val raw = ctx.getSharedPreferences("library", Context.MODE_PRIVATE).getString("items", "[]") ?: "[]"
        try {
            val arr = JSONArray(raw)
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                out.add(
                    Manga(
                        id = o.getString("id"),
                        title = o.getString("title"),
                        coverUrl = o.optString("coverUrl").ifBlank { null },
                        description = o.optString("description"),
                        year = if (o.has("year")) o.optInt("year") else null,
                        status = o.optString("status"),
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
        for (m in items) {
            val o = JSONObject()
            o.put("id", m.id)
            o.put("title", m.title)
            o.put("coverUrl", m.coverUrl ?: "")
            o.put("description", m.description)
            o.put("status", m.status)
            o.put("source", m.source)
            if (m.year != null) o.put("year", m.year)
            arr.put(o)
        }
        ctx.getSharedPreferences("library", Context.MODE_PRIVATE).edit().putString("items", arr.toString()).apply()
    }
}
