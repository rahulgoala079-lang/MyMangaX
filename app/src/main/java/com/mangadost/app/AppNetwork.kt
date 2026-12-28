package com.mangadost.app

import okhttp3.Cookie
import okhttp3.Interceptor
import okhttp3.Response
import okhttp3.CookieJar
import okhttp3.Dns
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.dnsoverhttps.DnsOverHttps
import java.net.InetAddress

/** In-memory cookie jar shared by the API client, the kotatsu-parsers client and Coil. */
class SimpleCookieJar : CookieJar {
    private val store = HashMap<String, List<Cookie>>()

    /** Cached WebView cookies per host (reading CookieManager on every request is slow). */
    private val webViewCache = HashMap<String, Pair<Long, List<Cookie>>>()

    /** Forget cached WebView cookies (call after a captcha was solved in the WebView). */
    fun clearCache() {
        synchronized(webViewCache) {
            webViewCache.clear()
        }
        store.clear()
    }

    override fun saveFromResponse(url: HttpUrl, cookies: List<Cookie>) {
        if (cookies.isNotEmpty()) {
            store[url.host] = cookies
            webViewCache.remove(url.host)
            // Keep the WebView cookie store in sync (Cloudflare cf_clearance cookies).
            try {
                val cm = android.webkit.CookieManager.getInstance()
                for (c in cookies) cm.setCookie(url.toString(), c.toString())
            } catch (e: Exception) {
                // WebView not available
            }
        }
    }

    override fun loadForRequest(url: HttpUrl): List<Cookie> {
        val out = ArrayList<Cookie>(store[url.host].orEmpty())
        // Merge cookies the WebView holds (cf_clearance set by a Cloudflare challenge), cached for 30s.
        val cached = webViewCache[url.host]
        val now = System.currentTimeMillis()
        val webViewCookies: List<Cookie> = if (cached != null && now - cached.first < 30_000L) {
            cached.second
        } else {
            val list = ArrayList<Cookie>()
            try {
                val header = android.webkit.CookieManager.getInstance().getCookie(url.toString())
                if (!header.isNullOrBlank()) {
                    for (part in header.split(";")) {
                        val kv = part.trim()
                        val idx = kv.indexOf('=')
                        if (idx <= 0) continue
                        val name = kv.substring(0, idx).trim()
                        val value = kv.substring(idx + 1).trim()
                        list.add(Cookie.Builder().hostOnlyDomain(url.host).name(name).value(value).path("/").build())
                    }
                }
            } catch (e: Exception) {
                // WebView not available
            }
            webViewCache[url.host] = now to list
            list
        }
        for (c in webViewCookies) {
            if (out.none { it.name == c.name }) out.add(c)
        }
        return out
    }
}

/**
 * Shared network bits: DNS-over-HTTPS (Cloudflare 1.1.1.1 + Google 8.8.8.8) with system fallback,
 * and the shared cookie jar (Cloudflare clearance cookies survive between API and image requests).
 */
object AppNetwork {
    const val BROWSER_UA =
        "Mozilla/5.0 (Linux; Android 13; Pixel 7) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Mobile Safari/537.36"

    /** Referer per source host: mangadex.org for MangaDex, atsu.moe for Atsu, otherwise the host itself. */
    fun refererForHost(host: String): String = when {
        host.endsWith("mangadex.org") || host.endsWith("mangadex.network") -> "https://mangadex.org/"
        host.contains("atsu") -> "https://atsu.moe/"
        else -> "https://$host/"
    }

    val cookieJar: CookieJar = SimpleCookieJar()

    private fun doh(url: String): DnsOverHttps = DnsOverHttps.Builder()
        .client(
            OkHttpClient.Builder()
                .connectTimeout(3, java.util.concurrent.TimeUnit.SECONDS)
                .readTimeout(3, java.util.concurrent.TimeUnit.SECONDS)
                .build()
        )
        .url(url.toHttpUrl())
        .bootstrapDnsHosts(InetAddress.getByName("1.1.1.1"), InetAddress.getByName("1.0.0.1"), InetAddress.getByName("8.8.8.8"))
        .build()

    private val dohCloudflare: DnsOverHttps by lazy { doh("https://1.1.1.1/dns-query") }
    private val dohGoogle: DnsOverHttps by lazy { doh("https://8.8.8.8/dns-query") }

    private fun systemLookup(hostname: String): List<InetAddress> = try {
        Dns.SYSTEM.lookup(hostname)
    } catch (e: Exception) {
        emptyList()
    }

    private fun dohLookup(hostname: String): List<InetAddress> {
        val cf = try {
            dohCloudflare.lookup(hostname)
        } catch (e: Exception) {
            emptyList()
        }
        if (cf.isNotEmpty()) return cf
        return try {
            dohGoogle.lookup(hostname)
        } catch (e: Exception) {
            emptyList()
        }
    }

    /**
     * DoH first (Cloudflare, then Google), system resolver as fallback — except MangaDex hosts,
     * where the system DNS is tried first (it works there) and DoH only backs it up.
     */
    private val dnsCache = java.util.concurrent.ConcurrentHashMap<String, Pair<Long, List<InetAddress>>>()

    val dns: Dns = object : Dns {
        override fun lookup(hostname: String): List<InetAddress> {
            val cached = dnsCache[hostname]
            if (cached != null && System.currentTimeMillis() - cached.first < 300_000L && cached.second.isNotEmpty()) {
                return cached.second
            }
            val fresh = resolve(hostname)
            if (fresh.isNotEmpty()) dnsCache[hostname] = System.currentTimeMillis() to fresh
            return fresh
        }

        private fun resolve(hostname: String): List<InetAddress> {
            // System DNS is instant; DoH only kicks in when the ISP resolver fails or is blocked.
            val sys = systemLookup(hostname)
            if (sys.isNotEmpty()) return sys
            return dohLookup(hostname)
        }
    }

    /** The ONE OkHttpClient used by the API layer, the kotatsu-parsers context and Coil. */
    val client: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .dns(dns)
            .cookieJar(cookieJar)
            .connectTimeout(30, java.util.concurrent.TimeUnit.SECONDS)
            .readTimeout(30, java.util.concurrent.TimeUnit.SECONDS)
            .writeTimeout(30, java.util.concurrent.TimeUnit.SECONDS)
            .addInterceptor(SharedHeaderInterceptor())
            .build()
    }
}

/**
 * Adds a Chrome User-Agent and a source-matched Referer, rewrites the retired atsu.moe image host to
 * cdn.atsu.moe (with fallback), and retries MangaDex at-home page / cover URLs on uploads.mangadex.org.
 */
private class SharedHeaderInterceptor : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val request = chain.request()
        val builder = request.newBuilder()
        val host = request.url.host.lowercase()
        val path = request.url.encodedPath
        // MangaDex (API + uploads CDN) and /api/ hosts are happiest with a plain app User-Agent and no
        // Referer — a browser-looking request to *.mangadex.org triggers a Cloudflare challenge page.
        val isMangaDexHost = host.endsWith("mangadex.org") || host.endsWith("mangadex.network")
        val isApiHost = isMangaDexHost || path.startsWith("/api/")
        if (isApiHost) {
            builder.header("User-Agent", "MangaDost/2.3 (Android)")
            builder.removeHeader("Referer")
        } else {
            if (request.header("User-Agent") == null) {
                builder.header("User-Agent", AppNetwork.BROWSER_UA)
            }
            if (request.header("Referer") == null) {
                builder.header("Referer", AppNetwork.refererForHost(host))
            }
        }
        if (host.contains("atsu")) {
            if (request.header("Origin") == null) builder.header("Origin", "https://atsu.moe")
            // Only image paths (not the API) moved to the CDN: atsu.moe answers HTTP 410 for them now.
            if (host == "atsu.moe" && path.startsWith("/static/")) {
                val cdnRequest = builder.url(request.url.newBuilder().host("cdn.atsu.moe").build()).build()
                val cdnResponse = try {
                    chain.proceed(cdnRequest)
                } catch (e: Exception) {
                    null
                }
                if (cdnResponse != null) {
                    if (cdnResponse.isSuccessful) return cdnResponse
                    if (cdnResponse.code != 404 && cdnResponse.code != 410) return cdnResponse
                    cdnResponse.close()
                }
                return chain.proceed(builder.build())
            }
        }
        val response = chain.proceed(builder.build())
        // MangaDex at-home nodes (*.mangadex.network) expire quickly: retry the same page on uploads.mangadex.org.
        if (response.code == 404 && host.endsWith("mangadex.network") && path.startsWith("/data/")) {
            response.close()
            val retryUrl = request.url.newBuilder().host("uploads.mangadex.org").build()
            return chain.proceed(builder.url(retryUrl).build())
        }
        // Cover thumbnails: if the .256.jpg variant is missing, retry the original file.
        if (response.code == 404 && host == "uploads.mangadex.org" && path.contains("/covers/") && path.endsWith(".256.jpg")) {
            response.close()
            val original = path.removeSuffix(".256.jpg")
            val retryUrl = request.url.newBuilder().encodedPath(original).build()
            return chain.proceed(builder.url(retryUrl).build())
        }
        return response
    }
}
