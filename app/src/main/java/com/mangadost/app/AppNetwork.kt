package com.mangadost.app

import okhttp3.Cookie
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

    override fun saveFromResponse(url: HttpUrl, cookies: List<Cookie>) {
        if (cookies.isNotEmpty()) store[url.host] = cookies
    }

    override fun loadForRequest(url: HttpUrl): List<Cookie> = store[url.host].orEmpty()
}

/**
 * Shared network bits: DNS-over-HTTPS (Cloudflare 1.1.1.1 + Google 8.8.8.8) with system fallback,
 * and the shared cookie jar (Cloudflare clearance cookies survive between API and image requests).
 */
object AppNetwork {
    val cookieJar: CookieJar = SimpleCookieJar()

    private fun doh(url: String): DnsOverHttps = DnsOverHttps.Builder()
        .client(OkHttpClient.Builder().build())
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
    val dns: Dns = object : Dns {
        override fun lookup(hostname: String): List<InetAddress> {
            val h = hostname.lowercase()
            val mangaDexHost = h.endsWith("mangadex.org") || h.endsWith("mangadex.network")
            if (mangaDexHost) {
                val sys = systemLookup(hostname)
                if (sys.isNotEmpty()) return sys
                return dohLookup(hostname)
            }
            val viaDoh = dohLookup(hostname)
            if (viaDoh.isNotEmpty()) return viaDoh
            return systemLookup(hostname)
        }
    }
}
