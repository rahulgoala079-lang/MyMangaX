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
)

data class Chapter(
    val id: String,
    val title: String,
    val chapter: String,
    val volume: String,
    val pages: Int,
    val publishAt: String = "",
)

data class ChapterPages(val baseUrl: String, val hash: String, val files: List<String>)

object MangaApi {
    private const val BASE = "https://api.mangadex.org"
    private const val UPLOADS = "https://uploads.mangadex.org"

    private val client = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .build()

    private suspend fun getJson(url: String): JSONObject = withContext(Dispatchers.IO) {
        val request = Request.Builder()
            .url(url)
            .header("User-Agent", "MangaDost/1.0 (Android)")
            .build()
        client.newCall(request).execute().use { response ->
            val body = response.body?.string().orEmpty()
            if (!response.isSuccessful) throw RuntimeException("HTTP ${response.code}")
            JSONObject(body)
        }
    }

    private fun parseManga(o: JSONObject): Manga {
        val id = o.getString("id")
        val attrs = o.getJSONObject("attributes")
        val titles = attrs.optJSONObject("title") ?: JSONObject()
        val title = titles.optString("en").ifBlank {
            val firstKey = titles.keys().asSequence().firstOrNull()
            if (firstKey != null) titles.optString(firstKey) else "Untitled"
        }
        var fileName: String? = null
        val rel = o.optJSONArray("relationships")
        if (rel != null) {
            for (i in 0 until rel.length()) {
                val r = rel.getJSONObject(i)
                if (r.optString("type") == "cover_art") {
                    fileName = r.optJSONObject("attributes")?.optString("fileName")
                }
            }
        }
        val descs = attrs.optJSONObject("description")
        var desc = descs?.optString("en").orEmpty()
        if (desc.isBlank() && descs != null) {
            val k = descs.keys().asSequence().firstOrNull()
            if (k != null) desc = descs.optString(k)
        }
        return Manga(
            id = id,
            title = title,
            coverUrl = fileName?.let { "$UPLOADS/covers/$id/$it.512.jpg" },
            description = desc,
            year = if (attrs.isNull("year")) null else attrs.optInt("year"),
            status = attrs.optString("status"),
        )
    }

    suspend fun popular(limit: Int = 24): List<Manga> {
        val url = "$BASE/manga?limit=$limit&includes[]=cover_art&contentRating[]=safe" +
            "&hasAvailableChapters=true&availableTranslatedLanguage[]=en&order[followedCount]=desc"
        val arr = getJson(url).optJSONArray("data") ?: JSONArray()
        val out = ArrayList<Manga>()
        for (i in 0 until arr.length()) out.add(parseManga(arr.getJSONObject(i)))
        return out
    }

    suspend fun search(query: String, limit: Int = 24): List<Manga> {
        val q = URLEncoder.encode(query, "UTF-8")
        val url = "$BASE/manga?title=$q&limit=$limit&includes[]=cover_art&contentRating[]=safe" +
            "&hasAvailableChapters=true&availableTranslatedLanguage[]=en"
        val arr = getJson(url).optJSONArray("data") ?: JSONArray()
        val out = ArrayList<Manga>()
        for (i in 0 until arr.length()) out.add(parseManga(arr.getJSONObject(i)))
        return out
    }

    suspend fun manga(id: String): Manga {
        val o = getJson("$BASE/manga/$id?includes[]=cover_art").getJSONObject("data")
        return parseManga(o)
    }

    suspend fun chapters(mangaId: String): List<Chapter> {
        val url = "$BASE/manga/$mangaId/feed?translatedLanguage[]=en&order[chapter]=asc&limit=100"
        val arr = getJson(url).optJSONArray("data") ?: JSONArray()
        val out = ArrayList<Chapter>()
        for (i in 0 until arr.length()) {
            val o = arr.getJSONObject(i)
            val a = o.getJSONObject("attributes")
            out.add(
                Chapter(
                    id = o.getString("id"),
                    title = a.optString("title"),
                    chapter = a.optString("chapter"),
                    volume = a.optString("volume"),
                    pages = a.optInt("pages"),
                    publishAt = a.optString("publishAt"),
                )
            )
        }
        return out
    }

    suspend fun chapter(id: String): Chapter {
        val o = getJson("$BASE/chapter/$id").getJSONObject("data")
        val a = o.getJSONObject("attributes")
        return Chapter(
            id = o.getString("id"),
            title = a.optString("title"),
            chapter = a.optString("chapter"),
            volume = a.optString("volume"),
            pages = a.optInt("pages"),
            publishAt = a.optString("publishAt"),
        )
    }

    suspend fun pages(chapterId: String): ChapterPages {
        val j = getJson("$BASE/at-home/server/$chapterId")
        val base = j.getString("baseUrl")
        val ch = j.getJSONObject("chapter")
        val hash = ch.getString("hash")
        val data = ch.getJSONArray("data")
        val files = ArrayList<String>()
        for (i in 0 until data.length()) files.add(data.getString(i))
        return ChapterPages(base, hash, files)
    }
}
