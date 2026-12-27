package com.mangadost.app

import android.app.Application
import android.util.Log
import kotlinx.coroutines.CoroutineExceptionHandler

/** Application class: installs global crash guards so a bad source or network error never kills the app. */
class MangaDostApp : Application() {

    override fun onCreate() {
        super.onCreate()
        installCrashHandler()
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
