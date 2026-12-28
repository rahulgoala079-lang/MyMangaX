package com.mangadost.app

import android.app.Application
import android.util.Log
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.disk.DiskCache
import coil.memory.MemoryCache
import kotlinx.coroutines.CoroutineExceptionHandler
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import okhttp3.Response

/** Application class: crash guards + a memory-bounded Coil image loader for high-res manga pages. */
class MangaDostApp : Application(), ImageLoaderFactory {

    override fun newImageLoader(): ImageLoader = ImageLoader.Builder(this)
        .memoryCache {
            // 20% of the app's available memory, so page bitmaps can never OOM the app.
            MemoryCache.Builder(this)
                .maxSizePercent(0.20)
                .build()
        }
        .diskCache {
            DiskCache.Builder()
                .directory(cacheDir.resolve("image_cache_v2"))
                .maxSizeBytes(256L * 1024 * 1024)
                .build()
        }
        // Software bitmaps: very large manga pages would otherwise fail as hardware bitmaps.
        .allowHardware(false)
        .crossfade(true)
        // Every image request (covers + chapter pages) gets a browser User-Agent and the source Referer.
        .okHttpClient {
            OkHttpClient.Builder()
                .dns(AppNetwork.dns)
                .cookieJar(AppNetwork.cookieJar)
                .addInterceptor(ImageHeaderInterceptor())
                .build()
        }
        // AVIF decoder: Atsu chapter pages are .avif and BitmapFactory cannot decode them on older Android.
        .components {
            add(AvifImageDecoderFactory())
        }
        .build()

    override fun onCreate() {
        super.onCreate()
        installCrashHandler()
        Updates.ensureChannel(this)
    }

    private fun installCrashHandler() {
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            Log.e(TAG, "Uncaught exception on ${thread.name}", throwable)
            // Real errors (OOM, etc.) still crash; network / parser exceptions are swallowed.
            if (throwable is Error) {
                previous?.uncaughtException(thread, throwable)
            }
        }
    }

    companion object {
        private const val TAG = "MangaDost"

        val coroutineExceptionHandler = CoroutineExceptionHandler { _, throwable ->
            Log.e(TAG, "Coroutine exception", throwable)
        }
    }
}


/**
 * Coil image requests for manga sources often fail (blank images / HTTP 403) without a Referer.
 * This injects a browser User-Agent and the matching Referer (the image host itself) if missing.
 */
private class ImageHeaderInterceptor : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val request = chain.request()
        val builder = request.newBuilder()
        if (request.header("User-Agent") == null) {
            builder.header(
                "User-Agent",
                "Mozilla/5.0 (Linux; Android 13; Pixel 7) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Mobile Safari/537.36",
            )
        }
        val host = request.url.host.lowercase()
        // Dynamic Referer: MangaDex CDN wants mangadex.org, Atsu wants atsu.moe, other CDNs their own host.
        val referer = when {
            host.endsWith("mangadex.org") || host.endsWith("mangadex.network") -> "https://mangadex.org/"
            host.contains("atsu") -> "https://atsu.moe/"
            else -> "https://$host/"
        }
        if (request.header("Referer") == null) builder.header("Referer", referer)
        if (host.contains("atsu")) {
            if (request.header("Origin") == null) builder.header("Origin", "https://atsu.moe")
            if (host == "atsu.moe") {
                // Atsumaru moved its static CDN to cdn.atsu.moe: atsu.moe now answers HTTP 410 Gone.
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
                // cdn.atsu.moe did not have this path - fall back to the original URL.
                return chain.proceed(builder.build())
            }
        }
        val response = chain.proceed(builder.build())
        // MangaDex at-home nodes (*.mangadex.network) expire quickly: retry the same page on uploads.mangadex.org.
        if (response.code == 404 && host.endsWith("mangadex.network") && request.url.encodedPath.startsWith("/data/")) {
            response.close()
            val retryUrl = request.url.newBuilder().host("uploads.mangadex.org").build()
            return chain.proceed(builder.url(retryUrl).build())
        }
        // Cover thumbnails: if the .256.jpg variant is missing, retry the original file.
        if (response.code == 404 && host == "uploads.mangadex.org" && request.url.encodedPath.contains("/covers/") && request.url.encodedPath.endsWith(".256.jpg")) {
            response.close()
            val original = request.url.encodedPath.removeSuffix(".256.jpg")
            val retryUrl = request.url.newBuilder().encodedPath(original).build()
            return chain.proceed(builder.url(retryUrl).build())
        }
        return response
    }
}
