package com.mangadost.app

import android.content.Context
import androidx.compose.runtime.mutableStateListOf
import okhttp3.Cookie
import okhttp3.CookieJar
import okhttp3.HttpUrl
import okhttp3.OkHttpClient
import okhttp3.Response
import org.json.JSONArray
import org.koitharu.kotatsu.parsers.MangaLoaderContext
import org.koitharu.kotatsu.parsers.MangaParser
import org.koitharu.kotatsu.parsers.bitmap.Bitmap as KtBitmap
import org.koitharu.kotatsu.parsers.bitmap.Rect as KtRect
import org.koitharu.kotatsu.parsers.config.ConfigKey
import org.koitharu.kotatsu.parsers.config.MangaSourceConfig
import org.koitharu.kotatsu.parsers.model.ContentRating
import org.koitharu.kotatsu.parsers.model.MangaListFilter
import org.koitharu.kotatsu.parsers.model.MangaParserSource
import org.koitharu.kotatsu.parsers.model.MangaSource
import org.koitharu.kotatsu.parsers.model.MangaState
import org.koitharu.kotatsu.parsers.model.MangaPage
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.async
import kotlinx.coroutines.launch
import org.koitharu.kotatsu.parsers.model.SortOrder
import org.koitharu.kotatsu.parsers.model.Manga as KtManga
import org.koitharu.kotatsu.parsers.model.MangaChapter as KtChapter
import java.net.URLDecoder
import java.net.URLEncoder
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit

private object DefaultSourceConfig : MangaSourceConfig {
    private val values = HashMap<String, Any>()

    override fun <T> get(key: ConfigKey<T>): T {
        val v = values[key.key]
        if (v != null) {
            @Suppress("UNCHECKED_CAST")
            return v as T
        }
        return key.defaultValue
    }
}

/** App side implementation of kotatsu-parsers MangaLoaderContext (shared OkHttp client + cookie jar). */
class AppMangaLoaderContext : MangaLoaderContext() {
    private val jar = AppNetwork.cookieJar

    override val httpClient: OkHttpClient = AppNetwork.client

    override val cookieJar: CookieJar = jar

    /** The parsers in use: the built-in ones, or a newer bundle downloaded by ParsersUpdater. */
    override val parsers: org.koitharu.kotatsu.parsers.ParsersBundle
        get() = ActiveParsers.bundle

    @Deprecated("Provide a base url")
    override suspend fun evaluateJs(script: String): String? = null

    override suspend fun evaluateJs(baseUrl: String, script: String, timeout: Long): String? = null

    override fun getConfig(source: MangaSource): MangaSourceConfig = DefaultSourceConfig

    override fun getDefaultUserAgent(): String =
        "Mozilla/5.0 (Linux; Android 13; Pixel 7) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Mobile Safari/537.36"

    override fun redrawImageResponse(response: Response, redraw: (image: KtBitmap) -> KtBitmap): Response = response

    override fun createBitmap(width: Int, height: Int): KtBitmap =
        AndroidKtBitmap(android.graphics.Bitmap.createBitmap(width, height, android.graphics.Bitmap.Config.ARGB_8888))
}

/** Wraps android.graphics.Bitmap behind the kotatsu-parsers Bitmap abstraction. */
private class AndroidKtBitmap(val bmp: android.graphics.Bitmap) : KtBitmap {
    override val width: Int get() = bmp.width

    override val height: Int get() = bmp.height

    override fun drawBitmap(sourceBitmap: KtBitmap, src: KtRect, dst: KtRect) {
        val source = (sourceBitmap as? AndroidKtBitmap)?.bmp ?: return
        val canvas = android.graphics.Canvas(bmp)
        val srcRect = android.graphics.Rect(src.left, src.top, src.right, src.bottom)
        val dstRect = android.graphics.Rect(dst.left, dst.top, dst.right, dst.bottom)
        canvas.drawBitmap(source, srcRect, dstRect, null)
    }
}

/** Directory of all kotatsu-parsers sources + pinned list (pinned sources appear in the app source switcher). */
object KotatsuSources {
    val pinned = mutableStateListOf<String>()
    private var loaded = false

    fun load(ctx: Context) {
        if (loaded) return
        loaded = true
        pinned.clear()
        val raw = ctx.getSharedPreferences("kotatsu_sources", Context.MODE_PRIVATE).getString("pinned", "[]") ?: "[]"
        try {
            val arr = JSONArray(raw)
            for (i in 0 until arr.length()) pinned.add(arr.getString(i))
        } catch (e: Exception) {
            pinned.clear()
        }
    }

    /** Re-reads the enabled source list from disk (used by "Manga sources → update"). */
    fun reload(ctx: Context) {
        loaded = false
        load(ctx)
    }

    /** Every source of the parsers in use (built-in, or a newer downloaded bundle). */
    fun all(): List<org.koitharu.kotatsu.parsers.model.ParserMangaSource> = ActiveParsers.bundle.sources

    fun byName(name: String): org.koitharu.kotatsu.parsers.model.ParserMangaSource? =
        ActiveParsers.bundle.findSource(name)

    fun label(name: String): String = byName(name)?.title ?: name

    fun isPinned(name: String): Boolean = pinned.contains(name)

    fun togglePin(ctx: Context, name: String) {
        if (pinned.contains(name)) pinned.remove(name) else pinned.add(name)
        persist(ctx)
    }

    fun pin(ctx: Context, name: String) {
        if (!pinned.contains(name)) {
            pinned.add(name)
            persist(ctx)
        }
    }

    fun unpin(ctx: Context, name: String) {
        pinned.remove(name)
        persist(ctx)
    }

    fun moveUp(name: String) {
        val i = pinned.indexOf(name)
        if (i > 0) {
            val tmp = pinned[i - 1]
            pinned[i - 1] = pinned[i]
            pinned[i] = tmp
        }
    }

    fun moveDown(name: String) {
        val i = pinned.indexOf(name)
        if (i >= 0 && i < pinned.size - 1) {
            val tmp = pinned[i + 1]
            pinned[i + 1] = pinned[i]
            pinned[i] = tmp
        }
    }

    fun persist(ctx: Context) {
        val arr = JSONArray()
        for (x in pinned) arr.put(x)
        ctx.getSharedPreferences("kotatsu_sources", Context.MODE_PRIVATE).edit().putString("pinned", arr.toString()).apply()
    }

    /** Heuristic NSFW source name detection (used when "Disable NSFW" is on). */
    private val nsfwWords = listOf(
        "eros", "hentai", "porn", "nsfw", "18", "adult", "sexy", "yaoi", "yuri", "smut", "lewd", "doujin",
        "erotica", "milf", "xxx", "jav", "toomics", "manhwa18", "hiperdex", "omega", "webtoon18",
    )

    fun isNsfwSource(name: String): Boolean {
        // kotatsu-parsers marks adult-only sources with ContentType.HENTAI
        val src = byName(name)
        if (src != null && src.contentType == org.koitharu.kotatsu.parsers.model.ContentType.HENTAI) return true
        val lower = label(name).lowercase() + " " + name.lowercase()
        return nsfwWords.any { lower.contains(it) }
    }
}

/** Bridge between kotatsu-parsers models/parsers and the app's own Manga/Chapter/ChapterPages models. */
object KotatsuBridge {
    private val context = AppMangaLoaderContext()
    private val parsers = HashMap<String, MangaParser>()

    private fun sourceOf(sourceId: String): org.koitharu.kotatsu.parsers.model.ParserMangaSource =
        KotatsuSources.byName(sourceId.removePrefix("kt:"))
            ?: throw RuntimeException("Unknown source: $sourceId")

    private fun parserOf(sourceId: String): MangaParser {
        val src = sourceOf(sourceId)
        return parsers.getOrPut(src.name) { context.newParserInstance(src) }
    }

    /** Turns protocol-relative / relative parser cover URLs into absolute https URLs. */
    private fun normalizeCoverUrl(raw: String?, domain: String): String? =
        sanitizeImageUrl(raw, "https://$domain")

    private fun statusOf(state: MangaState?): String = when (state) {
        MangaState.ONGOING -> "ongoing"
        MangaState.FINISHED -> "completed"
        MangaState.PAUSED -> "hiatus"
        MangaState.ABANDONED -> "cancelled"
        else -> ""
    }

    private fun numStr(f: Float): String =
        if (f == f.toInt().toFloat()) f.toInt().toString() else f.toString()

    private fun isoDate(millis: Long): String =
        SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date(millis))

    private fun toManga(m: KtManga, sourceId: String): Manga = Manga(
        id = URLEncoder.encode(m.url, "UTF-8"),
        title = m.title.ifBlank { m.altTitles.firstOrNull { it.isNotBlank() } ?: "Untitled" },
        coverUrl = normalizeCoverUrl(m.coverUrl ?: m.largeCoverUrl, parserOf(sourceId).domain),
        description = m.description.orEmpty(),
        year = null,
        status = statusOf(m.state),
        source = sourceId,
        authors = m.authors.joinToString(", "),
        chapters = m.chapters?.size,
        adult = m.contentRating == ContentRating.ADULT,
        tags = m.tags.joinToString(", ") { it.title },
    )

    private fun buildManga(p: MangaParser, url: String): KtManga = KtManga(
        id = 0L,
        title = "",
        altTitles = emptySet(),
        url = url,
        // Parsers often fetch details from manga.publicUrl, so it has to be absolute.
        publicUrl = if (url.startsWith("http")) url else "https://${p.domain}/" + url.trimStart('/'),
        rating = 0f,
        contentRating = null,
        coverUrl = null,
        tags = emptySet(),
        state = null,
        authors = emptySet(),
        source = p.source,
    )

    private fun toChapter(c: KtChapter, mangaIdEncoded: String): Chapter = Chapter(
        id = mangaIdEncoded + "|" + URLEncoder.encode(c.url, "UTF-8"),
        title = c.title.orEmpty(),
        chapter = numStr(c.number),
        volume = if (c.volume > 0) c.volume.toString() else "",
        pages = 0,
        publishAt = if (c.uploadDate > 0) isoDate(c.uploadDate) else "",
    )

    private fun decode(s: String): String = try {
        URLDecoder.decode(s, "UTF-8")
    } catch (e: Exception) {
        s
    }

    suspend fun browse(sourceId: String, sort: String, limit: Int, genre: String?, status: String?, page: Int = 1): List<Manga> {
        val p = parserOf(sourceId)
        val orders = p.availableSortOrders
        val order = when {
            sort == "latest" && orders.contains(SortOrder.UPDATED) -> SortOrder.UPDATED
            orders.contains(SortOrder.POPULARITY) -> SortOrder.POPULARITY
            orders.isNotEmpty() -> orders.first()
            else -> SortOrder.POPULARITY
        }
        val states = if (status == "completed") setOf(MangaState.FINISHED) else emptySet()
        val filter = MangaListFilter(states = states)
        val offset = (page - 1).coerceAtLeast(0) * limit
        return p.getList(offset = offset, order = order, filter = filter).map { toManga(it, sourceId) }
    }

    suspend fun search(sourceId: String, query: String): List<Manga> {
        val p = parserOf(sourceId)
        val orders = p.availableSortOrders
        val order = when {
            orders.contains(SortOrder.RELEVANCE) -> SortOrder.RELEVANCE
            orders.isNotEmpty() -> orders.first()
            else -> SortOrder.POPULARITY
        }
        return p.getList(offset = 0, order = order, filter = MangaListFilter(query = query))
            .map { toManga(it, sourceId) }
    }

    /**
     * getDetails() is slow (it fetches the page + chapters); reuse it for a couple of minutes.
     * The reader opens four loads at once (pages, chapter, manga, chapters) — a mutex makes them
     * share ONE getDetails request instead of firing four at the site.
     */
    private val detailsCache = java.util.concurrent.ConcurrentHashMap<String, Pair<Long, KtManga>>()
    private val detailsMutex = kotlinx.coroutines.sync.Mutex()

    private suspend fun details(p: MangaParser, sourceId: String, mangaUrl: String): KtManga {
        val key = "$sourceId|$mangaUrl"
        val hit = detailsCache[key]
        if (hit != null && System.currentTimeMillis() - hit.first < 120_000L) return hit.second
        return detailsMutex.withLock {
            val again = detailsCache[key]
            if (again != null && System.currentTimeMillis() - again.first < 120_000L) return@withLock again.second
            val now = System.currentTimeMillis()
            val full = p.getDetails(buildManga(p, mangaUrl))
            detailsCache[key] = now to full
            full
        }
    }

    /**
     * "Update sources": drops every cached parser / details / page list and re-reads the enabled source
     * list, so the next request builds fresh parser instances.
     */
    fun refresh(ctx: Context) {
        parsers.clear()
        detailsCache.clear()
        pagesCache.clear()
        KotatsuSources.reload(ctx)
    }

    /** kotatsu-parsers-redo revision the app was built with (shown in About). */
    fun parsersRevision(): String = try {
        context.parsers.revision
    } catch (e: Exception) {
        ""
    }

    /** When the parser code was last changed, in seconds since the epoch (0 when unknown). */
    fun parsersVersionSeconds(): Long = try {
        context.parsers.version
    } catch (e: Exception) {
        0L
    }

    /** Absolute page URL of a manga (used for the "Verify in WebView" flow). */
    fun mangaPageUrl(sourceId: String, mangaId: String): String? = try {
        val p = parserOf(sourceId)
        val u = decode(mangaId)
        if (u.startsWith("http")) u else "https://${p.domain}/" + u.trimStart('/')
    } catch (e: Exception) {
        null
    }

    suspend fun manga(sourceId: String, id: String): Manga {
        val p = parserOf(sourceId)
        val full = details(p, sourceId, decode(id))
        return toManga(full, sourceId)
    }

    suspend fun chapters(sourceId: String, mangaId: String): List<Chapter> {
        val p = parserOf(sourceId)
        val mangaUrl = decode(mangaId)
        val full = details(p, sourceId, mangaUrl)
        val list = full.chapters ?: emptyList()
        if (list.isNotEmpty()) return list.map { toChapter(it, mangaId) }
        // Madara themes load the chapter list over AJAX when the HTML list is empty.
        return madaraAjaxChapters(p, mangaUrl, mangaId)
    }

    /** POST {mangaUrl}/ajax/chapters/ (X-Requested-With) — Madara's AJAX chapter list. */
    private suspend fun madaraAjaxChapters(p: MangaParser, mangaUrl: String, mangaId: String): List<Chapter> {
        val absManga = if (mangaUrl.startsWith("http")) mangaUrl else "https://${p.domain}/" + mangaUrl.trimStart('/')
        val url = absManga.trimEnd('/') + "/ajax/chapters/"
        val html = try {
            val request = okhttp3.Request.Builder()
                .url(url)
                .header("User-Agent", context.getDefaultUserAgent())
                .header("X-Requested-With", "XMLHttpRequest")
                .post(okhttp3.RequestBody.create(null, ByteArray(0)))
                .build()
            context.httpClient.newCall(request).execute().use { it.body?.string().orEmpty() }
        } catch (e: Exception) {
            ""
        }
        if (html.isBlank()) return emptyList()
        return try {
            val doc = org.jsoup.Jsoup.parse(html, absManga)
            val out = ArrayList<Chapter>()
            val seen = HashSet<String>()
            for (a in doc.select(".wp-manga-chapter a, li.wp-manga-chapter a, .chapter-link a, a[href*='chapter']")) {
                val href = a.attr("href").trim()
                if (href.isBlank() || href.startsWith("#")) continue
                val chapterUrl = if (href.startsWith("http")) href else "https://${p.domain}/" + href.trimStart('/')
                if (!seen.add(chapterUrl)) continue
                val text = a.text().trim()
                val num = Regex("([0-9]+(?:\\.[0-9]+)?)").find(text)?.groupValues?.getOrNull(1).orEmpty()
                val synthetic = KtChapter(
                    id = chapterUrl.hashCode().toLong(),
                    title = text.ifBlank { null },
                    number = num.toFloatOrNull() ?: 0f,
                    volume = 0,
                    url = chapterUrl,
                    scanlator = null,
                    uploadDate = 0L,
                    branch = null,
                    source = p.source,
                )
                out.add(toChapter(synthetic, mangaId))
            }
            out.sortedBy { it.chapter.toDoubleOrNull() ?: 0.0 }
        } catch (e: Exception) {
            emptyList()
        }
    }

    private suspend fun findChapter(sourceId: String, p: MangaParser, chapterId: String): Pair<Chapter, KtChapter>? {
        val parts = chapterId.split("|")
        val mangaUrl = decode(parts[0])
        val chapterUrl = decode(parts.getOrElse(1) { parts[0] })
        val full = details(p, sourceId, mangaUrl)
        val c = full.chapters?.firstOrNull { it.url == chapterUrl }
        if (c != null) return toChapter(c, parts[0]) to c
        // The chapter may have come from the Madara AJAX chapter list (absolute URL) - build it directly.
        if (chapterUrl.startsWith("http")) {
            val synthetic = KtChapter(
                id = chapterUrl.hashCode().toLong(),
                title = null,
                number = 0f,
                volume = 0,
                url = chapterUrl,
                scanlator = null,
                uploadDate = 0L,
                branch = null,
                source = p.source,
            )
            return toChapter(synthetic, parts[0]) to synthetic
        }
        return null
    }

    suspend fun chapter(sourceId: String, id: String): Chapter {
        val p = parserOf(sourceId)
        val found = findChapter(sourceId, p, id)
        return found?.first ?: Chapter(id = id, title = "", chapter = "", volume = "", pages = 0)
    }

    /** Absolute chapter page URL (used as the Referer for its page images). */
    fun chapterPageUrl(sourceId: String, chapterId: String): String? {
        val parts = chapterId.split("|")
        if (parts.size < 2) return null
        return try {
            val p = parserOf(sourceId)
            val chapterUrl = decode(parts[1])
            if (chapterUrl.startsWith("http")) chapterUrl else "https://${p.domain}/" + chapterUrl.trimStart('/')
        } catch (e: Exception) {
            null
        }
    }

    /** Resolved page URLs, so reopening a chapter is instant (5 minutes). */
    private val pagesCache = java.util.concurrent.ConcurrentHashMap<String, Pair<Long, List<String>>>()

    suspend fun pages(sourceId: String, chapterId: String): ChapterPages {
        val cacheKey = "$sourceId|$chapterId"
        val cached = pagesCache[cacheKey]
        if (cached != null && System.currentTimeMillis() - cached.first < 300_000L && cached.second.isNotEmpty()) {
            return ChapterPages(cached.second)
        }
        val p = parserOf(sourceId)
        val found = findChapter(sourceId, p, chapterId) ?: throw RuntimeException("Chapter not found")
        val pages = p.getPages(found.second)
        val urls = ArrayList<String>(resolvePages(p, pages))
        if (urls.isEmpty()) {
            // Fallback for sources whose parser returned nothing: scrape the chapter page HTML ourselves.
            val chapterUrl = chapterPageUrl(sourceId, chapterId)
            if (chapterUrl != null) urls.addAll(scrapePages(chapterUrl))
        }
        if (urls.isNotEmpty()) pagesCache[cacheKey] = System.currentTimeMillis() to urls.toList()
        return ChapterPages(urls)
    }

    /**
     * MangaPage.url is often an indirect reference that has to be resolved with the parser
     * (gallery parsers fetch the page HTML for it - one request per page). Resolve them in
     * parallel with a small concurrency cap instead of one by one, which used to make adult
     * sources hang on "loading pages" for a minute.
     */
    private val pageScope = kotlinx.coroutines.CoroutineScope(
        kotlinx.coroutines.SupervisorJob() + kotlinx.coroutines.Dispatchers.IO,
    )

    /**
     * Kotatsu-style fast page list: returns immediately after the chapter page is fetched, then each
     * page image URL is resolved in the background into a snapshot list (4 at a time). The reader
     * shows a spinner per page until its entry is filled in, so a 30-page gallery chapter opens at once.
     */
    suspend fun pagesLazy(sourceId: String, chapterId: String): ChapterPages {
        val cacheKey = "$sourceId|$chapterId"
        val cached = pagesCache[cacheKey]
        if (cached != null && System.currentTimeMillis() - cached.first < 300_000L && cached.second.isNotEmpty()) {
            return ChapterPages(cached.second)
        }
        val p = parserOf(sourceId)
        val found = findChapter(sourceId, p, chapterId) ?: throw RuntimeException("Chapter not found")
        val pages = p.getPages(found.second)
        if (pages.isEmpty()) {
            val chapterUrl = chapterPageUrl(sourceId, chapterId)
            val scraped = if (chapterUrl != null) scrapePages(chapterUrl) else emptyList()
            return ChapterPages(scraped)
        }
        val out = androidx.compose.runtime.mutableStateListOf<String>()
        repeat(pages.size) { out.add("") }
        val base = "https://${p.domain}"
        pageScope.launch {
            try {
                val permits = Semaphore(4)
                coroutineScope {
                    pages.mapIndexed { index, pg ->
                        async {
                            val url = if (imageExtRegex.containsMatchIn(pg.url)) {
                                sanitizeImageUrl(pg.url, base)
                            } else {
                                permits.withPermit {
                                    val resolved = runCatching { p.getPageUrl(pg) }.getOrElse { pg.url }
                                    sanitizeImageUrl(resolved, base)
                                }
                            }
                            if (url != null) out[index] = url
                        }
                    }.awaitAll()
                }
                val done = out.toList()
                if (done.isNotEmpty() && done.all { it.isNotBlank() }) {
                    pagesCache[cacheKey] = System.currentTimeMillis() to done
                }
            } catch (e: Exception) {
                // leave whatever resolved so far
            }
        }
        return ChapterPages(out)
    }

    private val imageExtRegex = Regex("\\.(jpe?g|png|webp|avif|gif|bmp)(\\?.*)?$", RegexOption.IGNORE_CASE)

    private suspend fun resolvePages(p: MangaParser, pages: List<MangaPage>): List<String> = coroutineScope {
        // Gallery parsers fetch one HTML page per page image, so resolve them all in parallel (16 at a time).
        val permits = Semaphore(16)
        val base = "https://${p.domain}"
        pages.map { pg ->
            async {
                // A direct image URL needs no extra request.
                if (imageExtRegex.containsMatchIn(pg.url)) {
                    sanitizeImageUrl(pg.url, base)
                } else {
                    permits.withPermit {
                        val resolved = runCatching { p.getPageUrl(pg) }.getOrElse { pg.url }
                        sanitizeImageUrl(resolved, base)
                    }
                }
            }
        }.awaitAll().filterNotNull()
    }

    /** Scrapes a chapter page for images, honouring lazy-load attributes in priority order. */
    private suspend fun scrapePages(chapterUrl: String): List<String> {
        val html = try {
            val request = okhttp3.Request.Builder()
                .url(chapterUrl)
                .header("User-Agent", context.getDefaultUserAgent())
                .build()
            context.httpClient.newCall(request).execute().use { it.body?.string().orEmpty() }
        } catch (e: Exception) {
            ""
        }
        if (html.isBlank()) return emptyList()
        return try {
            val doc = org.jsoup.Jsoup.parse(html, chapterUrl)
            val out = ArrayList<String>()
            val selectors = listOf(
                ".reading-content img",
                ".page-break img",
                "#readerarea img",
                ".chapter-content img",
                ".entry-content img",
                "article img",
            )
            for (sel in selectors) {
                for (img in doc.select(sel)) {
                    val raw = img.attr("data-src")
                        .ifBlank { img.attr("data-lazy-src") }
                        .ifBlank { img.attr("data-cfsrc") }
                        .ifBlank { img.attr("data-original") }
                        .ifBlank { img.attr("srcset").substringBefore(" ").trim() }
                        .ifBlank { img.attr("src") }
                    if (raw.isBlank() || raw.startsWith("data:")) continue
                    val clean = sanitizeImageUrl(raw, chapterUrl) ?: continue
                    if (clean.contains("1x1") || clean.contains("spacer") || clean.contains("blank.")) continue
                    if (!out.contains(clean)) out.add(clean)
                }
                if (out.isNotEmpty()) break
            }
            out
        } catch (e: Exception) {
            emptyList()
        }
    }

    suspend fun rating(sourceId: String, id: String): Double? {
        return try {
            val p = parserOf(sourceId)
            val full = p.getDetails(buildManga(p, decode(id)))
            if (full.rating > 0f) full.rating * 2.0 else null
        } catch (e: Exception) {
            null
        }
    }
}
