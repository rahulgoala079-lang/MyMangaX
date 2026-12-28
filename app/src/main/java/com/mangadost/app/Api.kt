package com.mangadost.app

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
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
    val authors: String = "",
    val chapters: Int? = null,
    val adult: Boolean = false,
    val tags: String = "",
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

/** App-wide NSFW flags, loaded from Prefs on start and updated by the Settings screen. */
object Nsfw {
    var hideAdult: Boolean = false
    var incognito: String = "ask"

    fun load(ctx: android.content.Context) {
        hideAdult = Prefs.bool(ctx, "nsfw_disable", false)
        incognito = Prefs.str(ctx, "nsfw_incognito", "ask")
    }

    /** Words that mark a title / synopsis / tag as adult (Omega and some parsers give no adult flag). */
    private val adultRegex = Regex(
        "\\b(hentai|nsfw|xxx|porn|porno|sex|sexy|milf|smut|ecchi|lewd|erotic|yaoi|yuri|doujin|ntr|netorare|" +
            "uncensored|nude|nudity|breasts?|rape|incest|fetish|bdsm|orgasm|masturbat\\w*|horny|slut|whore|" +
            "mature|pornographic|borderline h|sexual violence|adult only|18\\+)\\b",
        RegexOption.IGNORE_CASE,
    )

    /** Source names / domains that are adult by definition. */
    private val nsfwSourceRegex = Regex(
        "(hentai|adult|18\\+|nsfw|porn|erotica|doujin|milf|xxx|jav|toomics|manhwa18|hiperdex|omega|webtoon18)",
        RegexOption.IGNORE_CASE,
    )

    /** True when the title / description / tags read like an adult manga. */
    fun looksAdult(title: String, description: String = "", tags: String = ""): Boolean {
        if (title.contains("[18+]") || title.contains("(18+)") || title.contains("uncensored", true)) return true
        return adultRegex.containsMatchIn(title) ||
            adultRegex.containsMatchIn(description) ||
            adultRegex.containsMatchIn(tags)
    }

    fun isAdult(m: Manga): Boolean = m.adult || looksAdult(m.title, m.description, m.tags)

    /** True when a source (by id or display name) is an adult source. */
    fun isNsfwSource(id: String, label: String): Boolean =
        nsfwSourceRegex.containsMatchIn(id) || nsfwSourceRegex.containsMatchIn(label)

    fun filter(list: List<Manga>): List<Manga> = if (hideAdult) list.filter { !isAdult(it) } else list
}

object Sources {
    const val ALL = "all"
    const val MANGADEX = "mangadex"
    const val ATSU = "atsu"
    const val OMEGA = "omega"

    val builtinLabels = listOf(
        MANGADEX to "MangaDex",
        ATSU to "Atsu",
        OMEGA to "Omega",
    )

    /** Built-in sources + pinned kotatsu-parsers sources (NSFW sources dropped while "Hide NSFW" is on). */
    val labels: List<Pair<String, String>>
        get() = (builtinLabels + KotatsuSources.pinned.map { ktSourceId(it) to KotatsuSources.label(it) })
            .filter { !Nsfw.hideAdult || !Nsfw.isNsfwSource(it.first, it.second) }

    fun ktSourceId(enumName: String): String = "kt:$enumName"

    fun isKotatsu(id: String): Boolean = id.startsWith("kt:")

    fun label(id: String): String = when {
        id == ALL -> "All sources"
        isKotatsu(id) -> KotatsuSources.label(id.removePrefix("kt:"))
        else -> builtinLabels.firstOrNull { it.first == id }?.second ?: id
    }

    /** Genre + status chips offered on the Explore screen. */
    val catalogFilters: List<CatalogFilter> = CatalogFilter.entries
}

/** A genre or status chip from the catalogue filter row. */
enum class CatalogFilter(val label: String, val genre: String? = null, val status: String? = null) {
    ALL("All"),
    ACTION("Action", genre = "Action"),
    ROMANCE("Romance", genre = "Romance"),
    FANTASY("Fantasy", genre = "Fantasy"),
    ONGOING("Ongoing", status = "ongoing"),
    COMPLETED("Completed", status = "completed"),
}

private fun JSONObject.str(key: String): String {
    if (!has(key) || isNull(key)) return ""
    return optString(key)
}

/** Joins a JSONArray of strings/objects into a comma separated string (JSONArray has no joinToString). */
private fun jsonArrayJoin(arr: JSONArray?): String {
    if (arr == null) return ""
    val parts = ArrayList<String>()
    for (i in 0 until arr.length()) {
        val v = arr.opt(i) ?: continue
        val s = v.toString().trim()
        if (s.isNotEmpty() && s != "null") parts.add(s)
    }
    return parts.joinToString(", ")
}

object MangaApi {
    private const val DEX = "https://api.mangadex.org"
    private const val DEX_UPLOADS = "https://uploads.mangadex.org"
    private const val ATSU = "https://atsu.moe"
    private const val OMEGA = "https://omegaapi.vercel.app/api/v1"

    private val client: OkHttpClient = AppNetwork.client

    private fun fetchText(url: String): Pair<Int, String> {
        val request = Request.Builder()
            .url(url)
            .header("Accept", "application/json")
            .build()
        client.newCall(request).execute().use { response ->
            val body = response.body?.string().orEmpty()
            return response.code to body
        }
    }

    private suspend fun getText(url: String): String = withContext(Dispatchers.IO) {
        var (code, body) = fetchText(url)
        var looksHtml = body.trimStart().startsWith("<")
        if (code == 403 || code == 503 || looksHtml) {
            // One quiet retry: Cloudflare challenges are often transient.
            try {
                Thread.sleep(700)
            } catch (e: InterruptedException) {
                // ignore
            }
            val second = fetchText(url)
            code = second.first
            body = second.second
            looksHtml = body.trimStart().startsWith("<")
        }
        if (code !in 200..299) {
            if (looksHtml || code == 403 || code == 503) {
                throw RuntimeException("Blocked (HTTP $code) — ISP/network block, DoH retry failed")
            }
            throw RuntimeException("HTTP $code")
        }
        if (looksHtml) {
            throw RuntimeException("ISP/Network blocked (HTML response) — try again in a moment")
        }
        body
    }

    private suspend fun getJson(url: String): JSONObject = JSONObject(getText(url))

    private suspend fun getArray(url: String): JSONArray = JSONArray(getText(url))

    // ---------- MangaDex ----------

    /** contentRating[] params: safe + suggestive always; erotica + pornographic only when NSFW is allowed. */
    private fun dexContentRatings(): String =
        if (Nsfw.hideAdult) "&contentRating[]=safe&contentRating[]=suggestive"
        else "&contentRating[]=safe&contentRating[]=suggestive&contentRating[]=erotica&contentRating[]=pornographic"

    private fun dexParseManga(o: JSONObject): Manga {
        val id = o.getString("id")
        val attrs = o.getJSONObject("attributes")
        val titles = attrs.optJSONObject("title") ?: JSONObject()
        var title = titles.str("en")
        if (title.isBlank()) {
            val firstKey = titles.keys().asSequence().firstOrNull()
            if (firstKey != null) title = titles.str(firstKey)
        }
        if (title.isBlank()) {
            val alts = attrs.optJSONArray("altTitles")
            if (alts != null) {
                for (i in 0 until alts.length()) {
                    val obj = alts.optJSONObject(i) ?: continue
                    val k = obj.keys().asSequence().firstOrNull() ?: continue
                    val v = obj.str(k)
                    if (v.isNotBlank()) {
                        title = v
                        break
                    }
                }
            }
        }
        if (title.isBlank()) title = "Untitled"

        var fileName: String? = null
        val authorNames = ArrayList<String>()
        val rel = o.optJSONArray("relationships")
        if (rel != null) {
            for (i in 0 until rel.length()) {
                val r = rel.getJSONObject(i)
                when (r.str("type")) {
                    "cover_art" -> fileName = r.optJSONObject("attributes")?.str("fileName")
                    "author" -> {
                        val name = r.optJSONObject("attributes")?.str("name").orEmpty()
                        if (name.isNotBlank() && !authorNames.contains(name)) authorNames.add(name)
                    }
                }
            }
        }
        val lastChapter = attrs.str("lastChapter").toDoubleOrNull()?.toInt()
        val descs = attrs.optJSONObject("description")
        var desc = descs?.str("en").orEmpty()
        if (desc.isBlank() && descs != null) {
            val k = descs.keys().asSequence().firstOrNull()
            if (k != null) desc = descs.str(k)
        }
        return Manga(
            id = id,
            title = title,
            coverUrl = dexCoverUrl(id, fileName),
            description = desc,
            year = if (attrs.isNull("year")) null else attrs.optInt("year"),
            status = attrs.str("status"),
            source = Sources.MANGADEX,
            authors = authorNames.joinToString(", "),
            chapters = lastChapter,
            adult = attrs.str("contentRating") == "erotica" || attrs.str("contentRating") == "pornographic",
            tags = dexTags(attrs),
        )
    }

    private fun dexTags(attrs: JSONObject): String {
        val arr = attrs.optJSONArray("tags") ?: return ""
        val names = ArrayList<String>()
        for (i in 0 until arr.length()) {
            val nameObj = arr.optJSONObject(i)?.optJSONObject("attributes")?.optJSONObject("name") ?: continue
            val name = nameObj.str("en").ifBlank { nameObj.keys().asSequence().firstOrNull()?.let { nameObj.str(it) }.orEmpty() }
            if (name.isNotBlank()) names.add(name)
        }
        return names.joinToString(", ")
    }

    /** MangaDex tag ids, fetched once and cached by lower-case English name. */
    private var dexTags: Map<String, String>? = null

    private suspend fun dexTagId(name: String): String? {
        var map = dexTags
        if (map == null) {
            val built = HashMap<String, String>()
            try {
                val arr = getJson("$DEX/manga/tag").optJSONArray("data") ?: JSONArray()
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    val en = o.optJSONObject("attributes")?.optJSONObject("name")?.optString("en").orEmpty()
                    if (en.isNotBlank()) built[en.lowercase()] = o.getString("id")
                }
            } catch (e: Exception) {
                // fall through: filtering is skipped when the tag list cannot be loaded
            }
            if (built.isNotEmpty()) {
                dexTags = built
                map = built
            }
        }
        return map?.get(name.lowercase())
    }

    private suspend fun dexBrowse(sort: String, limit: Int, genre: String? = null, status: String? = null, page: Int = 1): List<Manga> {
        val order = if (sort == "latest") "order[latestUploadedChapter]=desc" else "order[followedCount]=desc"
        val offset = ((page - 1).coerceAtLeast(0)) * limit
        val sb = StringBuilder("$DEX/manga?limit=$limit&offset=$offset&includes[]=cover_art&includes[]=author${dexContentRatings()}" +
            "&hasAvailableChapters=true&availableTranslatedLanguage[]=en&$order")
        if (status != null) {
            sb.append("&status[]=").append(status)
        } else if (sort == "completed") {
            sb.append("&status[]=completed")
        }
        if (genre != null) {
            val tagId = dexTagId(genre)
            // MangaDex query params are plural: includedTags[] / includedTagsMode
            if (tagId != null) sb.append("&includedTags[]=").append(tagId).append("&includedTagsMode=AND")
        }
        val arr = getJson(sb.toString()).optJSONArray("data") ?: JSONArray()
        val out = ArrayList<Manga>()
        for (i in 0 until arr.length()) out.add(dexParseManga(arr.getJSONObject(i)))
        return out
    }

    private suspend fun dexSearch(query: String, limit: Int = 24): List<Manga> {
        val q = URLEncoder.encode(query, "UTF-8")
        val url = "$DEX/manga?title=$q&limit=$limit&includes[]=cover_art&includes[]=author${dexContentRatings()}" +
            "&hasAvailableChapters=true&availableTranslatedLanguage[]=en"
        val arr = getJson(url).optJSONArray("data") ?: JSONArray()
        val out = ArrayList<Manga>()
        for (i in 0 until arr.length()) out.add(dexParseManga(arr.getJSONObject(i)))
        return out
    }

    private suspend fun dexManga(id: String): Manga {
        val o = getJson("$DEX/manga/$id?includes[]=cover_art&includes[]=author").getJSONObject("data")
        val manga = dexParseManga(o)
        if (manga.coverUrl != null) return manga
        // The cover_art relationship can be missing from the response - ask the /cover endpoint.
        val fileName = try {
            getJson("$DEX/cover?manga[]=$id&limit=1")
                .optJSONArray("data")?.optJSONObject(0)
                ?.optJSONObject("attributes")?.str("fileName")
        } catch (e: Exception) {
            null
        }
        return if (fileName.isNullOrBlank()) manga else manga.copy(coverUrl = dexCoverUrl(id, fileName))
    }

    /** Clean MangaDex cover URL: https://uploads.mangadex.org/covers/{mangaId}/{fileName}.256.jpg */
    private fun dexCoverUrl(mangaId: String, rawFileName: String?): String? {
        val fileName = rawFileName?.trim().orEmpty()
        if (fileName.isEmpty()) return null
        return "$DEX_UPLOADS/covers/$mangaId/$fileName.256.jpg"
    }

    private suspend fun dexChapters(mangaId: String): List<Chapter> {
        val base = "$DEX/manga/$mangaId/feed?limit=100&order[chapter]=desc" +
            "&includeExternalUrl=0&includeEmptyPages=0&includeUnavailable=0&includeFuturePublishAt=0" +
            dexContentRatings()
        var arr = getJson("$base&translatedLanguage[]=en").optJSONArray("data") ?: JSONArray()
        if (arr.length() == 0) {
            // No English chapters: fall back to every language the title has.
            arr = getJson(base).optJSONArray("data") ?: JSONArray()
        }
        val out = ArrayList<Chapter>()
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val a = o.optJSONObject("attributes") ?: continue
            // MangaDex returns null for title / chapter / volume / externalUrl very often - str() handles null.
            val external = a.str("externalUrl")
            val pages = a.optInt("pages", 0)
            // External-only chapters (no pages on MangaDex) can't be read in the app - skip them.
            if (external.isNotBlank()) continue
            val chapterId = o.optString("id", "")
            if (chapterId.isBlank()) continue
            out.add(
                Chapter(
                    id = chapterId,
                    title = a.str("title"),
                    chapter = a.str("chapter"),
                    volume = a.str("volume"),
                    pages = pages,
                    publishAt = a.str("publishAt"),
                )
            )
        }
        // The feed is requested newest-first; the UI expects oldest-first, so sort by chapter number.
        val sorted = out.sortedBy { it.chapter.toDoubleOrNull() ?: Double.MAX_VALUE }
        return sorted.distinctBy { it.id }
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

    // ---------- Atsu (atsu.moe) ----------

    private fun atsuStatus(s: String): String = when (s.lowercase()) {
        "ongoing" -> "ongoing"
        "completed" -> "completed"
        "hiatus" -> "hiatus"
        "cancelled", "canceled" -> "cancelled"
        else -> ""
    }

    private fun atsuCover(o: JSONObject): String? {
        var p = o.str("poster")
        if (p.isBlank()) p = o.str("image")
        if (p.isBlank()) p = o.str("largeImage")
        if (p.isBlank()) return null
        val full = if (p.startsWith("http")) p else if (p.startsWith("/")) "$ATSU$p" else "$ATSU/static/$p"
        // Also rewrites atsu.moe -> cdn.atsu.moe (atsu.moe answers 410 Gone).
        return sanitizeImageUrl(full, ATSU)
    }

    private fun atsuAuthors(o: JSONObject): String {
        val arr = o.optJSONArray("authors") ?: return ""
        val names = ArrayList<String>()
        for (i in 0 until arr.length()) {
            val name = arr.optString(i).trim()
            if (name.isNotBlank() && !names.contains(name)) names.add(name)
        }
        return names.joinToString(", ")
    }

    private fun atsuParse(o: JSONObject): Manga = Manga(
        id = o.str("id"),
        title = o.str("title").ifBlank { o.str("englishTitle") }
            .ifBlank { o.optJSONArray("otherNames")?.optString(0).orEmpty() }
            .ifBlank { "Untitled" },
        coverUrl = atsuCover(o),
        description = o.str("synopsis"),
        year = if (o.isNull("year")) null else o.optInt("year"),
        status = atsuStatus(o.str("status")),
        source = Sources.ATSU,
        authors = atsuAuthors(o),
        chapters = if (o.isNull("chapterCount")) null else o.optInt("chapterCount").takeIf { it > 0 },
        adult = o.optBoolean("isAdult", false),
    )

    private fun atsuHits(j: JSONObject): List<Manga> {
        val out = ArrayList<Manga>()
        val hits = j.optJSONArray("hits") ?: JSONArray()
        for (i in 0 until hits.length()) {
            val doc = hits.getJSONObject(i).optJSONObject("document") ?: continue
            out.add(atsuParse(doc))
        }
        return out
    }

    /** Atsu genre ids used by the Explore filter chips (from atsu.moe's own genre list). */
    private val atsuGenres = mapOf(
        "action" to "39",
        "adventure" to "37",
        "comedy" to "6",
        "drama" to "31",
        "fantasy" to "36",
        "romance" to "9",
        "sci-fi" to "1",
        "slice of life" to "7",
        "supernatural" to "22",
        "thriller" to "19",
        "tragedy" to "5",
    )

    private suspend fun atsuBrowse(sort: String, limit: Int, genre: String? = null, status: String? = null, page: Int = 1): List<Manga> {
        val filters = ArrayList<String>()
        if (genre != null) {
            val genreId = atsuGenres[genre.lowercase()]
            if (genreId != null) filters.add("genreIds:=$genreId")
        }
        if (status != null) {
            filters.add("status:=${if (status == "completed") "Completed" else "Ongoing"}")
        }
        if (filters.isNotEmpty()) {
            val filterBy = URLEncoder.encode(filters.joinToString(" && "), "UTF-8")
            val url = "$ATSU/collections/manga/documents/search?q=*&limit=$limit&page=$page&query_by=title&filter_by=$filterBy" +
                "&include_fields=id,title,poster,status,year,synopsis,authors,chapterCount,isAdult"
            return atsuHits(getJson(url))
        }
        if (sort == "completed") {
            val url = "$ATSU/collections/manga/documents/search?q=*&limit=$limit&page=$page&query_by=title" +
                "&filter_by=status:=Completed&include_fields=id,title,poster,status,year,synopsis,authors,chapterCount,isAdult"
            return atsuHits(getJson(url))
        }
        val path = if (sort == "latest") "recentlyUpdated" else "popular"
        val j = getJson("$ATSU/api/home2/$path?offset=${(page - 1).coerceAtLeast(0) * limit}&limit=$limit&mediums=Comic")
        val items = j.optJSONArray("items") ?: JSONArray()
        val out = ArrayList<Manga>()
        for (i in 0 until items.length()) {
            val o = items.getJSONObject(i)
            val medium = o.str("medium")
            if (medium.isNotBlank() && medium != "Comic") continue
            out.add(atsuParse(o))
        }
        return out
    }

    private suspend fun atsuSearch(query: String, limit: Int = 24): List<Manga> {
        val q = URLEncoder.encode(query, "UTF-8")
        val url = "$ATSU/collections/manga/documents/search?q=$q&limit=$limit" +
            "&query_by=title,englishTitle,otherNames,authors&include_fields=id,title,poster,status,year,synopsis,authors,chapterCount,isAdult"
        return atsuHits(getJson(url))
    }

    private suspend fun atsuManga(id: String): Manga {
        val info = getJson("$ATSU/api/manga/info?mangaId=$id")
        val page = try {
            getJson("$ATSU/api/manga/page?id=$id").optJSONObject("mangaPage")
        } catch (e: Exception) {
            null
        }
        val src = page ?: info
        var title = info.str("title").ifBlank { src.str("title") }
        var cover: String? = null
        var authors = ""
        var chapterCount: Int? = null
        try {
            val filter = URLEncoder.encode("id:=$id", "UTF-8")
            val j = getJson("$ATSU/collections/manga/documents/search?q=*&limit=1&query_by=title" +
                "&filter_by=$filter&include_fields=id,title,poster,status,year,synopsis,authors,chapterCount,isAdult")
            val doc = j.optJSONArray("hits")?.optJSONObject(0)?.optJSONObject("document")
            if (doc != null) {
                if (title.isBlank()) title = doc.str("title")
                // The search index poster is exactly what the Explore grid shows and loads fine.
                cover = atsuCover(doc)
                authors = atsuAuthors(doc)
                chapterCount = if (doc.isNull("chapterCount")) null else doc.optInt("chapterCount").takeIf { it > 0 }
            }
        } catch (e: Exception) {
            // details from the search index are optional
        }
        if (cover == null) cover = atsuCover(src)
        return Manga(
            id = id,
            title = title.ifBlank { "Untitled" },
            coverUrl = cover,
            description = src.str("synopsis"),
            year = null,
            status = atsuStatus(src.str("status")),
            source = Sources.ATSU,
            authors = authors,
            chapters = chapterCount,
        )
    }

    private suspend fun atsuChapters(mangaId: String): List<Chapter> {
        val j = getJson("$ATSU/api/manga/info?mangaId=$mangaId")
        val arr = j.optJSONArray("chapters") ?: JSONArray()
        val seen = HashSet<String>()
        val out = ArrayList<Chapter>()
        for (i in 0 until arr.length()) {
            val o = arr.getJSONObject(i)
            var num = o.str("number")
            if (num.isBlank()) {
                // Some chapters only carry "Chapter 12" in the title - pull the number out of it.
                val found = Regex("(?i)chapter\\s*([0-9]+(?:\\.[0-9]+)?)").find(o.str("title"))
                num = found?.groupValues?.getOrNull(1).orEmpty()
            }
            // Dedupe by chapter id: the same chapter number can exist for several scanlators.
            val key = o.str("id")
            if (key.isBlank() || !seen.add(key)) continue
            val rawTitle = o.str("title")
            val generic = "chapter $num"
            out.add(
                Chapter(
                    id = "$mangaId:${o.str("id")}",
                    title = if (rawTitle.equals(generic, ignoreCase = true)) "" else rawTitle,
                    chapter = num,
                    volume = "",
                    pages = o.optInt("pageCount"),
                    publishAt = "",
                )
            )
        }
        out.sortBy { it.chapter.toDoubleOrNull() ?: 0.0 }
        return out
    }

    private suspend fun atsuChapter(chapterId: String): Chapter {
        val parts = chapterId.split(":")
        val mangaId = parts[0]
        val chapId = parts.getOrElse(1) { parts[0] }
        val j = getJson("$ATSU/api/read/chapter?mangaId=$mangaId&chapterId=$chapId")
        val ch = j.optJSONObject("readChapter") ?: j
        val num = ch.str("number")
        val rawTitle = ch.str("title")
        val generic = "chapter $num"
        return Chapter(
            id = chapterId,
            title = if (rawTitle.equals(generic, ignoreCase = true)) "" else rawTitle,
            chapter = num,
            volume = "",
            pages = ch.optJSONArray("pages")?.length() ?: 0,
            publishAt = "",
        )
    }

    private suspend fun atsuPages(chapterId: String): ChapterPages {
        val parts = chapterId.split(":")
        val mangaId = parts[0]
        val chapId = parts.getOrElse(1) { parts[0] }
        val j = getJson("$ATSU/api/read/chapter?mangaId=$mangaId&chapterId=$chapId")
        val ch = j.optJSONObject("readChapter") ?: j
        val pages = ch.optJSONArray("pages") ?: JSONArray()
        val urls = ArrayList<String>()
        for (i in 0 until pages.length()) {
            val img = pages.getJSONObject(i).str("image")
            sanitizeImageUrl(img, ATSU)?.let { urls.add(it) }
        }
        return ChapterPages(urls)
    }

    private suspend fun atsuRating(id: String): Double? {
        return try {
            val page = getJson("$ATSU/api/manga/page?id=$id").optJSONObject("mangaPage")
            val r = page?.optDouble("avgRating", -1.0) ?: -1.0
            if (r > 0) r else null
        } catch (e: Exception) {
            null
        }
    }

    // ---------- Omega (omegaapi.vercel.app) ----------

    private fun omegaStatus(s: String): String = when (s.lowercase()) {
        "ongoing" -> "ongoing"
        "completed" -> "completed"
        "hiatus" -> "hiatus"
        "cancelled", "canceled" -> "cancelled"
        else -> ""
    }

    private fun omegaParse(o: JSONObject): Manga {
        val slug = o.str("slug")
        val cover = o.str("cover").ifBlank { o.str("thumbnail") }
        return Manga(
            id = slug,
            title = o.str("title").ifBlank { o.str("alternativeNames").substringBefore(" | ") }.ifBlank { "Untitled" },
            coverUrl = sanitizeImageUrl(cover, OMEGA),
            description = o.str("description"),
            year = o.str("releaseYear").toIntOrNull(),
            status = omegaStatus(o.str("status")),
            source = Sources.OMEGA,
            authors = o.str("author"),
            chapters = if (o.isNull("chaptersCount")) null else o.optInt("chaptersCount"),
            adult = o.optBoolean("isAdult", false) || o.str("rating").equals("nsfw", true) ||
                Nsfw.looksAdult(o.str("title"), o.str("description"), jsonArrayJoin(o.optJSONArray("tags"))),
            tags = jsonArrayJoin(o.optJSONArray("tags")),
        )
    }

    private fun omegaList(j: JSONObject): List<Manga> {
        val arr = j.optJSONArray("data") ?: JSONArray()
        val out = ArrayList<Manga>()
        for (i in 0 until arr.length()) out.add(omegaParse(arr.getJSONObject(i)))
        return out
    }

    private suspend fun omegaBrowse(sort: String, limit: Int, genre: String?, status: String?, page: Int = 1): List<Manga> {
        val params = ArrayList<String>()
        params.add("perPage=$limit")
        params.add("page=${page.coerceAtLeast(1)}")
        when {
            status == "completed" -> params.add("status=completed")
            sort == "latest" -> params.add("sort=updated")
            else -> params.add("sort=views")
        }
        return omegaList(getJson("$OMEGA/series?" + params.joinToString("&")))
    }

    private suspend fun omegaSearch(query: String, limit: Int): List<Manga> {
        val q = URLEncoder.encode(query, "UTF-8")
        return omegaList(getJson("$OMEGA/series?q=$q&perPage=$limit"))
    }

    private suspend fun omegaManga(slug: String): Manga {
        val d = getJson("$OMEGA/series/$slug").optJSONObject("data")
            ?: return Manga(id = slug, title = "Untitled", coverUrl = null, source = Sources.OMEGA)
        return omegaParse(d)
    }

    private fun omegaChapterOf(slug: String, o: JSONObject): Chapter {
        val name = o.str("name")
        val num = name.removePrefix("Chapter ").trim()
        return Chapter(
            id = "$slug:${o.str("slug")}",
            title = o.str("title"),
            chapter = if (num == name) "" else num,
            volume = "",
            pages = 0,
            publishAt = o.str("createdAt"),
        )
    }

    private suspend fun omegaChapters(slug: String): List<Chapter> {
        val out = ArrayList<Chapter>()
        try {
            for (page in 1..5) {
                val j = try {
                    getJson("$OMEGA/series/$slug/chapters?perPage=100&page=$page")
                } catch (e: Exception) {
                    break
                }
                val arr = j.optJSONArray("data") ?: JSONArray()
                if (arr.length() == 0) break
                for (i in 0 until arr.length()) out.add(omegaChapterOf(slug, arr.getJSONObject(i)))
                val hasNext = j.optJSONObject("pagination")?.optBoolean("hasNext", false) ?: false
                if (!hasNext) break
            }
        } catch (e: Exception) {
            // fall through to the series payload below
        }
        if (out.isEmpty()) {
            // Fallback: /series/{slug} embeds the chapter list too.
            try {
                val arr = getJson("$OMEGA/series/$slug").optJSONObject("data")?.optJSONArray("chapters") ?: JSONArray()
                for (i in 0 until arr.length()) out.add(omegaChapterOf(slug, arr.getJSONObject(i)))
            } catch (e: Exception) {
                // nothing else to try
            }
        }
        out.sortBy { it.chapter.toDoubleOrNull() ?: 0.0 }
        return out.distinctBy { it.id }
    }

    private suspend fun omegaChapter(chapterId: String): Chapter {
        val parts = chapterId.split(":")
        val slug = parts[0]
        val chSlug = parts.getOrElse(1) { parts[0] }
        val d = getJson("$OMEGA/chapter/$slug/$chSlug").optJSONObject("data") ?: JSONObject()
        val name = d.str("name")
        val num = name.removePrefix("Chapter ").trim()
        return Chapter(
            id = chapterId,
            title = d.str("title"),
            chapter = if (num == name) "" else num,
            volume = "",
            pages = d.optJSONArray("images")?.length() ?: 0,
            publishAt = d.str("createdAt"),
        )
    }

    private suspend fun omegaPages(chapterId: String): ChapterPages {
        val parts = chapterId.split(":")
        val slug = parts[0]
        val chSlug = parts.getOrElse(1) { parts[0] }
        val d = getJson("$OMEGA/chapter/$slug/$chSlug").optJSONObject("data") ?: JSONObject()
        val imgs = d.optJSONArray("images") ?: JSONArray()
        val urls = ArrayList<String>()
        for (i in 0 until imgs.length()) {
            val u = imgs.optString(i)
            sanitizeImageUrl(u, OMEGA)?.let { urls.add(it) }
        }
        return ChapterPages(urls)
    }

    private suspend fun omegaRating(slug: String): Double? {
        return try {
            val d = getJson("$OMEGA/series/$slug").optJSONObject("data")
            val r = d?.optDouble("rating", -1.0) ?: -1.0
            if (r > 0) r * 2 else null
        } catch (e: Exception) {
            null
        }
    }

    // ---------- Dispatcher ----------

    private fun interleave(lists: List<List<Manga>>): List<Manga> {
        val out = ArrayList<Manga>()
        val max = lists.maxOfOrNull { it.size } ?: 0
        for (i in 0 until max) {
            for (l in lists) {
                if (i < l.size) out.add(l[i])
            }
        }
        return out
    }

    suspend fun browseAll(sort: String, limit: Int = 24, genre: String? = null, status: String? = null, page: Int = 1): List<Manga> = coroutineScope {
        val lists = Sources.labels.map { (id, _) ->
            async {
                try {
                    when {
                        id == Sources.ATSU -> atsuBrowse(sort, limit, genre, status, page)
                        id == Sources.OMEGA -> omegaBrowse(sort, limit, genre, status, page)
                        Sources.isKotatsu(id) -> KotatsuBridge.browse(id, sort, limit, genre, status, page)
                        else -> dexBrowse(sort, limit, genre, status, page)
                    }
                } catch (e: Exception) {
                    emptyList<Manga>()
                }
            }
        }.awaitAll()
        interleave(lists)
    }

    suspend fun searchAll(query: String, limit: Int = 24): List<Manga> = coroutineScope {
        val lists = Sources.labels.map { (id, _) ->
            async {
                try {
                    when {
                        id == Sources.ATSU -> atsuSearch(query, limit)
                        id == Sources.OMEGA -> omegaSearch(query, limit)
                        Sources.isKotatsu(id) -> KotatsuBridge.search(id, query)
                        else -> dexSearch(query, limit)
                    }
                } catch (e: Exception) {
                    emptyList<Manga>()
                }
            }
        }.awaitAll()
        interleave(lists)
    }

    suspend fun browse(source: String, sort: String, limit: Int = 24, genre: String? = null, status: String? = null, page: Int = 1): List<Manga> {
        // "Hide NSFW" on: an adult source simply has nothing to show.
        if (Nsfw.hideAdult && source != Sources.ALL && Nsfw.isNsfwSource(source, Sources.label(source))) return emptyList()
        val list = when {
            source == Sources.ALL -> browseAll(sort, limit, genre, status, page)
            source == Sources.ATSU -> atsuBrowse(sort, limit, genre, status, page)
            source == Sources.OMEGA -> omegaBrowse(sort, limit, genre, status, page)
            Sources.isKotatsu(source) -> KotatsuBridge.browse(source, sort, limit, genre, status, page)
            else -> dexBrowse(sort, limit, genre, status, page)
        }
        return Nsfw.filter(list)
    }

    suspend fun search(source: String, query: String): List<Manga> {
        val list = when {
            source == Sources.ALL -> searchAll(query)
            source == Sources.ATSU -> atsuSearch(query, 24)
            source == Sources.OMEGA -> omegaSearch(query, 24)
            Sources.isKotatsu(source) -> KotatsuBridge.search(source, query)
            else -> dexSearch(query)
        }
        return Nsfw.filter(list)
    }

    suspend fun manga(source: String, id: String): Manga = when {
        source == Sources.ATSU -> atsuManga(id)
        source == Sources.OMEGA -> omegaManga(id)
        Sources.isKotatsu(source) -> KotatsuBridge.manga(source, id)
        else -> dexManga(id)
    }

    suspend fun chapters(source: String, mangaId: String): List<Chapter> = when {
        source == Sources.ATSU -> atsuChapters(mangaId)
        source == Sources.OMEGA -> omegaChapters(mangaId)
        Sources.isKotatsu(source) -> KotatsuBridge.chapters(source, mangaId)
        else -> dexChapters(mangaId)
    }

    suspend fun chapter(source: String, id: String): Chapter = when {
        source == Sources.ATSU -> atsuChapter(id)
        source == Sources.OMEGA -> omegaChapter(id)
        Sources.isKotatsu(source) -> KotatsuBridge.chapter(source, id)
        else -> dexChapter(id)
    }

    suspend fun pages(source: String, chapterId: String): ChapterPages = when {
        source == Sources.ATSU -> atsuPages(chapterId)
        source == Sources.OMEGA -> omegaPages(chapterId)
        Sources.isKotatsu(source) -> KotatsuBridge.pages(source, chapterId)
        else -> dexPages(chapterId)
    }

    suspend fun rating(source: String, id: String): Double? {
        return try {
            if (source == Sources.ATSU) {
                atsuRating(id)
            } else if (source == Sources.OMEGA) {
                omegaRating(id)
            } else if (Sources.isKotatsu(source)) {
                KotatsuBridge.rating(source, id)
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
            // The recommendation endpoint only accepts includes[]=manga (cover_art -> HTTP 400).
            val arr = getJson("$DEX/manga/$id/recommendation?includes[]=manga").optJSONArray("data") ?: JSONArray()
            val ids = ArrayList<String>()
            for (i in 0 until arr.length()) {
                val rec = arr.getJSONObject(i)
                val rels = rec.optJSONArray("relationships") ?: continue
                for (j in 0 until rels.length()) {
                    val r = rels.getJSONObject(j)
                    if (r.str("type") == "manga" && r.has("attributes")) {
                        val mid = r.str("id")
                        if (mid.isNotBlank() && !ids.contains(mid)) ids.add(mid)
                    }
                }
            }
            if (ids.isEmpty()) return emptyList()
            val query = ids.take(20).joinToString("&") { "ids[]=$it" }
            val data = getJson("$DEX/manga?$query&limit=20&includes[]=cover_art").optJSONArray("data") ?: JSONArray()
            val out = ArrayList<Manga>()
            for (i in 0 until data.length()) {
                try {
                    out.add(dexParseManga(data.getJSONObject(i)))
                } catch (e: Exception) {
                    // skip broken entry
                }
            }
            out
        } catch (e: Exception) {
            emptyList()
        }
    }
}
