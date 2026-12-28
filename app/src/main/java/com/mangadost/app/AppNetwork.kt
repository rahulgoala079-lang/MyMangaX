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

    /** DoH first; if a lookup fails (or returns nothing) fall back to the system resolver. */
    val dns: Dns = object : Dns {
        override fun lookup(hostname: String): List<InetAddress> {
            val viaDoh = try {
                doh.lookup(hostname)
            } catch (e: Exception) {
                emptyList()
            }
            if (viaDoh.isNotEmpty()) return viaDoh
            return try {
                Dns.SYSTEM.lookup(hostname)
            } catch (e: Exception) {
                emptyList()
            }
        }
    }
}
