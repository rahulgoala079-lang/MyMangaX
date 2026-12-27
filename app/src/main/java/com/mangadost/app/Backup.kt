package com.mangadost.app

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/** Backup / restore of library and bookmarks to a JSON file in the app's private files dir. */
object Backup {
    private fun file(ctx: Context) = File(ctx.filesDir, "backup.json")

    fun create(ctx: Context): String {
        return try {
            val root = JSONObject()
            val lib = JSONArray()
            for (m in Library.items) lib.put(mangaToJson(m))
            root.put("library", lib)
            val bm = JSONArray()
            for (b in Bookmarks.items) {
                bm.put(
                    JSONObject()
                        .put("mangaId", b.mangaId)
                        .put("chapterId", b.chapterId)
                        .put("label", b.label)
                        .put("page", b.page)
                        .put("source", b.source)
                )
            }
            root.put("bookmarks", bm)
            val f = file(ctx)
            f.writeText(root.toString())
            "Backup saved: ${f.name} (${f.length() / 1024} KB)"
        } catch (e: Exception) {
            "Backup failed: ${e.message}"
        }
    }

    fun restore(ctx: Context): String {
        val f = file(ctx)
        if (!f.exists()) return "No backup found yet — create one first."
        return try {
            val root = JSONObject(f.readText())
            var added = 0
            val lib = root.optJSONArray("library") ?: JSONArray()
            for (i in 0 until lib.length()) {
                val m = mangaFromJson(lib.getJSONObject(i))
                if (!Library.isSaved(m.id)) {
                    Library.toggle(ctx, m)
                    added++
                }
            }
            val bm = root.optJSONArray("bookmarks") ?: JSONArray()
            for (i in 0 until bm.length()) {
                val o = bm.getJSONObject(i)
                val b = Bookmark(
                    mangaId = o.optString("mangaId"),
                    chapterId = o.optString("chapterId"),
                    label = o.optString("label"),
                    page = o.optInt("page"),
                    source = o.optString("source").ifBlank { Sources.MANGADEX },
                )
                if (!Bookmarks.has(b.chapterId)) Bookmarks.put(ctx, b)
            }
            "Restored $added manga from backup"
        } catch (e: Exception) {
            "Restore failed: ${e.message}"
        }
    }
}
