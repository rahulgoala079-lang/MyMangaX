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
        .okHttpClient(AppNetwork.client)
        // AVIF decoder: Atsu chapter pages are .avif and BitmapFactory cannot decode them on older Android.
        .components {
            add(AvifImageDecoderFactory())
        }
        .build()

    override fun onCreate() {
        super.onCreate()
        installCrashHandler()
        Updates.ensureChannel(this)
        // Newer parsers without an app update: load an installed bundle and check for a newer one.
        ParsersUpdater.checkInBackground(this)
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
