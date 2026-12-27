package com.mangadost.app

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

data class Manga(
    val id: String,
    val title: String,
    val coverUrl: String?,
    val description: String = "",
    val year: Int? = null,
    val status: String = "",
    val source: String = Sources.MANGADEX,
)

data class Chapter(
    val id: String,
    val title: String,
    val chapter: String,
    val volume: String,
    val pages: Int,
    val publishAt: String = "",
)

data class ChapterPages(val urls: List<String>)

object Sources {
    const val MANGADEX = "mangadex"
    const val COMICK = "comick"

    val labels = listOf(
        MANGADEX to "MangaDex",
        COMICK to "Comick",
    )

    fun label(id: String): String = labels.firstOrNull { it.first == id }?.second ?: id
}

private fun JSONObject.str(key: String): String {
    if (!has(key) || isNull(key)) return ""
    return optString(key)
}

object MangaApi {
    private const val DEX = "https://api.mangadex.org"
    private const val DEX_UPLOADS = "https://uploads.mangadex.org"
    private const val COMICK = "https://api.comick.io"
    private const val COMICK_IMG = "https://meo.comick.pictures"

    private val client = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .build()

    private suspend fun getText(url: String): String = withContext(Dispatchers.IO) {
        val request = Request.Builder()
            .url(url)
            .header("User-Agent", "MangaDost/1.0 (Android)")
            .header("Accept", "application/json")
            .build()
        client.newCall(request).execute().use { response ->
            val body = response.body?.string().orEmpty()
            if (!response.isSuccessful) throw RuntimeException("HTTP ${response.code}")
            body
        }
    }

    private suspend fun getJson(url: String): JSONObject = JSONObject(getText(url))

    private suspend fun getArray(url: String): JSONArray = JSONArray(getText(url))

    // ---------- MangaDex ----------

    private fun dexParseManga(o: JSONObject): Manga {
        val id = o.getString("id")
        val attrs = o.getJSONObject("attributes")
        val titles = attrs.optJSONObject("title") ?: JSONObject()
        var title = titles.str("en")
        if (title.isBlank()) {
            val firstKey = titles.keys().asSequence().firstOrNull()
            if (firstKey != null) title = titles.str(firstKey)
        }
        if (title.isBlank()) title = "Untitled"

        var fileName: String? = null
        val rel = o.optJSONArray("relationships")
        if (rel != null) {
            for (i in 0 until rel.length()) {
                val r = rel.getJSONObject(i)
                if (r.str("type") == "cover_art") {
                    fileName = r.optJSONObject("attributes")?.str("fileName")
                }
            }
        }
        val descs = attrs.optJSONObject("description")
        var desc = descs?.str("en").orEmpty()
        if (desc.isBlank() && descs != null) {
            val k = descs.keys().asSequence().firstOrNull()
            if (k != null) desc = descs.str(k)
        }
        return Manga(
            id = id,
            title = title,
            coverUrl = fileName?.takeIf { it.isNotBlank() }?.let { "$DEX_UPLOADS/covers/$id/$it.512.jpg" },
            description = desc,
            year = if (attrs.isNull("year")) null else attrs.optInt("year"),
            status = attrs.str("status"),
            source = Sources.MANGADEX,
        )
    }

    private suspend fun dexBrowse(sort: String, limit: Int): List<Manga> {
        val order = if (sort == "latest") "order[latestUploadedChapter]=desc" else "order[followedCount]=desc"
        val status = if (sort == "completed") "&status[]=completed" else ""
        val url = "$DEX/manga?limit=$limit&includes[]=cover_art&contentRating[]=safe&hasAvailableChapters=true" +
            "&availableTranslatedLanguage[]=en&$order$status"
        val arr = getJson(url).optJSONArray("data") ?: JSONArray()
        val out = ArrayList<Manga>()
        for (i in 0 until arr.length()) out.add(dexParseManga(arr.getJSONObject(i)))
        return out
    }

    private suspend fun dexSearch(query: String, limit: Int = 24): List<Manga> {
        val q = URLEncoder.encode(query, "UTF-8")
        val url = "$DEX/manga?title=$q&limit=$limit&includes[]=cover_art&contentRating[]=safe" +
            "&hasAvailableChapters=true&availableTranslatedLanguage[]=en"
        val arr = getJson(url).optJSONArray("data") ?: JSONArray()
        val out = ArrayList<Manga>()
        for (i in 0 until arr.length()) out.add(dexParseManga(arr.getJSONObject(i)))
        return out
    }

    private suspend fun dexManga(id: String): Manga {
        val o = getJson("$DEX/manga/$id?includes[]=cover_art").getJSONObject("data")
        return dexParseManga(o)
    }

    private suspend fun dexChapters(mangaId: String): List<Chapter> {
        val url = "$DEX/manga/$mangaId/feed?translatedLanguage[]=en&order[chapter]=asc&limit=100"
        val arr = getJson(url).optJSONArray("data") ?: JSONArray()
        val out = ArrayList<Chapter>()
        for (i in 0 until arr.length()) {
            val o = arr.getJSONObject(i)
            val a = o.getJSONObject("attributes")
            out.add(
                Chapter(
                    id = o.getString("id"),
                    title = a.str("title"),
                    chapter = a.str("chapter"),
                    volume = a.str("volume"),
                    pages = a.optInt("pages"),
                    publishAt = a.str("publishAt"),
                )
            )
        }
        return out
    }

    private suspend fun dexChapter(id: String): Chapter {
        val o = getJson("$DEX/chapter/$id").getJSONObject("data")
        val a = o.getJSONObject("attributes")
        return Chapter(
            id = o.getString("id"),
            title = a.str("title"),
            chapter = a.str("chapter"),
            volume = a.str("volume"),
            pages = a.optInt("pages"),
            publishAt = a.str("publishAt"),
        )
    }

    private suspend fun dexPages(chapterId: String): ChapterPages {
        val j = getJson("$DEX/at-home/server/$chapterId")
        val base = j.getString("baseUrl")
        val ch = j.getJSONObject("chapter")
        val hash = ch.getString("hash")
        val data = ch.getJSONArray("data")
        val urls = ArrayList<String>()
        for (i in 0 until data.length()) urls.add("$base/data/$hash/${data.getString(i)}")
        return ChapterPages(urls)
    }

    // ---------- Comick ----------

    private fun comickStatus(num: Int): String = when (num) {
        1 -> "ongoing"
        2 -> "completed"
        3 -> "cancelled"
        4 -> "hiatus"
        else -> ""
    }

    private fun comickCover(o: JSONObject): String? {
        val covers = o.optJSONArray("md_covers")
        if (covers != null && covers.length() > 0) {
            val b2key = covers.getJSONObject(0).str("b2key")
            if (b2key.isNotBlank()) return "$COMICK_IMG/$b2key"
        }
        return null
    }

    private fun comickParseManga(o: JSONObject): Manga {
        var title = o.str("title")
        if (title.isBlank()) title = o.str("slug")
        if (title.isBlank()) title = "Untitled"
        return Manga(
            id = o.str("hid"),
            title = title,
            coverUrl = comickCover(o),
            description = o.str("desc"),
            year = if (o.isNull("year")) null else o.optInt("year"),
            status = comickStatus(o.optInt("status")),
            source = Sources.COMICK,
        )
    }

    private suspend fun comickBrowse(sort: String, limit: Int): List<Manga> {
        val extra = when (sort) {
            "latest" -> "sort=uploaded"
            "completed" -> "sort=user_follow_count&completed=1"
            else -> "sort=user_follow_count"
        }
        val url = "$COMICK/v1.0/search?limit=$limit&page=1&showall=true&t=false&$extra"
        val arr = getArray(url)
        val out = ArrayList<Manga>()
        for (i in 0 until arr.length()) out.add(comickParseManga(arr.getJSONObject(i)))
        return out
    }

    private suspend fun comickSearch(query: String, limit: Int = 24): List<Manga> {
        val q = URLEncoder.encode(query, "UTF-8")
        val arr = getArray("$COMICK/v1.0/search?q=$q&limit=$limit&page=1&showall=true&t=false")
        val out = ArrayList<Manga>()
        for (i in 0 until arr.length()) out.add(comickParseManga(arr.getJSONObject(i)))
        return out
    }

    private suspend fun comickManga(hid: String): Manga {
        val j = getJson("$COMICK/comic/$hid")
        val c = j.optJSONObject("comic") ?: j
        return comickParseManga(c)
    }

    private suspend fun comickChapters(hid: String): List<Chapter> {
        val out = ArrayList<Chapter>()
        val j = getJson("$COMICK/comic/$hid/chapters?lang=en&page=1")
        val arr = j.optJSONArray("chapters") ?: JSONArray()
        for (i in 0 until arr.length()) {
            val o = arr.getJSONObject(i)
            out.add(
                Chapter(
                    id = o.str("hid"),
                    title = o.str("title"),
                    chapter = o.str("chap"),
                    volume = o.str("vol"),
                    pages = 0,
                    publishAt = o.str("created_at"),
                )
            )
        }
        out.sortBy { it.chapter.toDoubleOrNull() ?: 0.0 }
        return out
    }

    private suspend fun comickChapter(hid: String): Chapter {
        val j = getJson("$COMICK/chapter/$hid?t=true&quality=high")
        val ch = j.optJSONObject("chapter") ?: j
        val images = ch.optJSONArray("md_images")
        return Chapter(
            id = ch.str("hid").ifBlank { hid },
            title = ch.str("title"),
            chapter = ch.str("chap"),
            volume = ch.str("vol"),
            pages = images?.length() ?: 0,
            publishAt = ch.str("created_at"),
        )
    }

    private suspend fun comickPages(chapterHid: String): ChapterPages {
        val j = getJson("$COMICK/chapter/$chapterHid?t=true&quality=high")
        val ch = j.optJSONObject("chapter") ?: j
        val images = ch.optJSONArray("md_images") ?: JSONArray()
        val urls = ArrayList<String>()
        for (i in 0 until images.length()) {
            val b2 = images.getJSONObject(i).str("b2key")
            if (b2.isNotBlank()) urls.add("$COMICK_IMG/$b2")
        }
        return ChapterPages(urls)
    }

    // ---------- Dispatcher ----------

    suspend fun browse(source: String, sort: String, limit: Int = 24): List<Manga> =
        if (source == Sources.COMICK) comickBrowse(sort, limit) else dexBrowse(sort, limit)

    suspend fun search(source: String, query: String): List<Manga> =
        if (source == Sources.COMICK) comickSearch(query) else dexSearch(query)

    suspend fun manga(source: String, id: String): Manga =
        if (source == Sources.COMICK) comickManga(id) else dexManga(id)

    suspend fun chapters(source: String, mangaId: String): List<Chapter> =
        if (source == Sources.COMICK) comickChapters(mangaId) else dexChapters(mangaId)

    suspend fun chapter(source: String, id: String): Chapter =
        if (source == Sources.COMICK) comickChapter(id) else dexChapter(id)

    suspend fun pages(source: String, chapterId: String): ChapterPages =
        if (source == Sources.COMICK) comickPages(chapterId) else dexPages(chapterId)

    suspend fun rating(source: String, id: String): Double? {
        return try {
            if (source == Sources.COMICK) {
                val j = getJson("$COMICK/comic/$id")
                val c = j.optJSONObject("comic") ?: j
                val r = c.str("bayesian_rating").ifBlank { c.str("rating") }
                r.toDoubleOrNull()
            } else {
                val j = getJson("$DEX/statistics/manga/$id")
                val st = j.optJSONObject("statistics")?.optJSONObject(id)
                val r = st?.optJSONObject("rating")?.optDouble("bayesian", -1.0) ?: -1.0
                if (r > 0) r else null
            }
        } catch (e: Exception) {
            null
        }
    }

    suspend fun related(source: String, id: String): List<Manga> {
        if (source != Sources.MANGADEX) return emptyList()
        return try {
            val arr = getJson("$DEX/manga/$id/recommendation?includes[]=manga&includes[]=cover_art&contentRating[]=safe")
                .optJSONArray("data") ?: JSONArray()
            val out = ArrayList<Manga>()
            for (i in 0 until arr.length()) {
                val rec = arr.getJSONObject(i)
                val rels = rec.optJSONArray("relationships") ?: continue
                for (j in 0 until rels.length()) {
                    val r = rels.getJSONObject(j)
                    if (r.str("type") == "manga" && r.has("attributes")) {
                        try {
                            out.add(dexParseManga(r))
                        } catch (e: Exception) {
                            // skip broken entry
                        }
                    }
                }
            }
            out
        } catch (e: Exception) {
            emptyList()
        }
    }
}
