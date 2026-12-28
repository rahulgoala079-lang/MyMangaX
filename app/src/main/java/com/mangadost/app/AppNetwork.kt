package com.mangadost.app

import okhttp3.Dns
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.dnsoverhttps.DnsOverHttps
import java.net.InetAddress

/** Shared DNS-over-HTTPS (Cloudflare 1.1.1.1) so ISP DNS blocks cannot break source / image hosts. */
object AppNetwork {
    private val doh: DnsOverHttps by lazy {
        DnsOverHttps.Builder()
            .client(OkHttpClient.Builder().build())
            .url("https://1.1.1.1/dns-query".toHttpUrl())
            .bootstrapDnsHosts(InetAddress.getByName("1.1.1.1"), InetAddress.getByName("1.0.0.1"))
            .build()
    }

    private fun systemLookup(hostname: String): List<InetAddress> = try {
        Dns.SYSTEM.lookup(hostname)
    } catch (e: Exception) {
        emptyList()
    }

    private fun dohLookup(hostname: String): List<InetAddress> = try {
        doh.lookup(hostname)
    } catch (e: Exception) {
        emptyList()
    }

    /**
     * DoH first, system resolver as fallback — except MangaDex hosts, where the system DNS is tried
     * first (it works there) and DoH only backs it up.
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
