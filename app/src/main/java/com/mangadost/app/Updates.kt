package com.mangadost.app

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.pm.PackageManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class UpdateCheckResult(val at: Long, val newChapters: Int, val mangas: Int, val summary: String)

/** Background "check for new chapters" logic: compares the library with the latest chapters and notifies. */
object Updates {
    const val CHANNEL_ID = "new_chapters"

    fun ensureChannel(ctx: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = ctx.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
            if (nm.getNotificationChannel(CHANNEL_ID) == null) {
                val ch = NotificationChannel(CHANNEL_ID, "New chapters", NotificationManager.IMPORTANCE_DEFAULT)
                ch.description = "New chapters of manga in your library"
                nm.createNotificationChannel(ch)
            }
        }
    }

    fun hasPermission(ctx: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return true
        return ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
    }

    fun isOnWifi(ctx: Context): Boolean {
        return try {
            val cm = ctx.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return true
            val network = cm.activeNetwork ?: return false
            val caps = cm.getNetworkCapabilities(network) ?: return false
            caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) || caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)
        } catch (e: Exception) {
            true
        }
    }

    fun frequencyMillis(ctx: Context): Long = when (Prefs.str(ctx, "updates_frequency", "default")) {
        "15m" -> 15L * 60 * 1000
        "1h" -> 60L * 60 * 1000
        "6h" -> 6L * 60 * 60 * 1000
        "daily" -> 24L * 60 * 60 * 1000
        else -> 12L * 60 * 60 * 1000
    }

    fun lastCheck(ctx: Context): UpdateCheckResult {
        val at = Prefs.str(ctx, "updates_last_check", "").toLongOrNull() ?: 0L
        val count = Prefs.str(ctx, "updates_last_count", "0").toIntOrNull() ?: 0
        val mangas = Prefs.str(ctx, "updates_last_mangas", "0").toIntOrNull() ?: 0
        val summary = Prefs.str(ctx, "updates_last_summary", "")
        return UpdateCheckResult(at, count, mangas, summary)
    }

    fun formatTime(at: Long): String =
        if (at <= 0L) "Never" else SimpleDateFormat("dd MMM yyyy, HH:mm", Locale.US).format(Date(at))

    suspend fun checkNow(ctx: Context): UpdateCheckResult = withContext(Dispatchers.IO) {
        if (Prefs.bool(ctx, "updates_wifi_only", false) && !isOnWifi(ctx)) {
            return@withContext lastCheck(ctx)
        }
        val feed = computeFeed()
        val chapters = feed.sumOf { it.newChapters.size }
        val summary = if (feed.isEmpty()) {
            "No new chapters"
        } else {
            feed.joinToString("; ") { "${it.manga.title} (+${it.newChapters.size})" }
        }
        val at = System.currentTimeMillis()
        Prefs.setStr(ctx, "updates_last_check", at.toString())
        Prefs.setStr(ctx, "updates_last_count", chapters.toString())
        Prefs.setStr(ctx, "updates_last_mangas", feed.size.toString())
        Prefs.setStr(ctx, "updates_last_summary", summary)
        val result = UpdateCheckResult(at, chapters, feed.size, summary)
        if (chapters > 0 && Prefs.bool(ctx, "check_updates", true)) notify(ctx, result)
        result
    }

    fun notify(ctx: Context, result: UpdateCheckResult) {
        if (!hasPermission(ctx)) return
        ensureChannel(ctx)
        val launch = ctx.packageManager.getLaunchIntentForPackage(ctx.packageName)
        val pi = if (launch != null) {
            PendingIntent.getActivity(ctx, 0, launch, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        } else {
            null
        }
        val text = if (result.newChapters == 1) "1 new chapter available" else "${result.newChapters} new chapters available"
        val n = NotificationCompat.Builder(ctx, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_menu_info_details)
            .setContentTitle(text)
            .setContentText(result.summary)
            .setStyle(NotificationCompat.BigTextStyle().bigText(result.summary))
            .setAutoCancel(true)
            .apply { if (pi != null) setContentIntent(pi) }
            .build()
        try {
            NotificationManagerCompat.from(ctx).notify(1001, n)
        } catch (e: SecurityException) {
            // permission revoked meanwhile
        }
    }

    // ---- WorkManager: background chapter checks every 6 hours ----

    const val WORK_NAME = "chapter_updates"

    fun scheduleWorker(ctx: Context) {
        try {
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build()
            val request = PeriodicWorkRequestBuilder<ChapterUpdateWorker>(6, TimeUnit.HOURS)
                .setConstraints(constraints)
                .build()
            WorkManager.getInstance(ctx).enqueueUniquePeriodicWork(
                WORK_NAME,
                ExistingPeriodicWorkPolicy.UPDATE,
                request,
            )
        } catch (e: Exception) {
            // WorkManager not initialised (should not happen) — ignore
        }
    }

    fun cancelWorker(ctx: Context) {
        try {
            WorkManager.getInstance(ctx).cancelUniqueWork(WORK_NAME)
        } catch (e: Exception) {
            // ignore
        }
    }

    /** Keeps the WorkManager schedule in sync with the "Check for new chapters" switch. */
    fun syncWorker(ctx: Context) {
        if (Prefs.bool(ctx, "check_updates", true)) scheduleWorker(ctx) else cancelWorker(ctx)
    }
}
