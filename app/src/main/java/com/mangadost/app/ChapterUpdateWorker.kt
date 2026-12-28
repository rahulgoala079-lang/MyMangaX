package com.mangadost.app

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * WorkManager worker that checks the library for new chapters in the background,
 * posts a grouped notification and (if enabled) auto-downloads the new chapters.
 */
class ChapterUpdateWorker(appContext: Context, params: WorkerParameters) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        try {
            val ctx = applicationContext
            if (!Prefs.bool(ctx, "check_updates", true)) return@withContext Result.success()
            if (Prefs.bool(ctx, "updates_wifi_only", true) && !Updates.isOnWifi(ctx)) return@withContext Result.success()

            val feed = computeFeed()
            val chapters = feed.sumOf { it.newChapters.size }
            val at = System.currentTimeMillis()
            val summary = if (feed.isEmpty()) "No new chapters" else feed.joinToString("; ") { "${it.manga.title} (+${it.newChapters.size})" }
            Prefs.setStr(ctx, "updates_last_check", at.toString())
            Prefs.setStr(ctx, "updates_last_count", chapters.toString())
            Prefs.setStr(ctx, "updates_last_mangas", feed.size.toString())
            Prefs.setStr(ctx, "updates_last_summary", summary)

            if (chapters > 0) {
                Updates.notify(ctx, UpdateCheckResult(at, chapters, feed.size, summary))
                if (Prefs.bool(ctx, "auto_download_new", false)) {
                    for (item in feed) {
                        for (ch in item.newChapters) {
                            Downloads.enqueueChapter(ctx, item.manga.source, item.manga.id, ch)
                        }
                    }
                }
            }
            Result.success()
        } catch (e: Exception) {
            Result.retry()
        }
    }
}
