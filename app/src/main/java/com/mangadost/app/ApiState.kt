package com.mangadost.app

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

data class ApiResult<T>(
    val data: T? = null,
    val error: String? = null,
    val loading: Boolean = false,
)

/** Runs [load] whenever [key] changes and exposes loading / data / error state. */
@Composable
fun <T> rememberApi(key: Any?, load: suspend () -> T): ApiResult<T> {
    var result by remember(key) { mutableStateOf(ApiResult<T>(loading = true)) }
    LaunchedEffect(key) {
        result = ApiResult(loading = true)
        result = try {
            // Every source / parser / network call runs on IO with a hard 15s guard so the UI never freezes.
            val holder = arrayOfNulls<Any>(1)
            val completed = withTimeoutOrNull(30_000L) {
                withContext(Dispatchers.IO) { holder[0] = load() }
                true
            } ?: false
            if (completed) {
                @Suppress("UNCHECKED_CAST")
                ApiResult(data = holder[0] as T)
            } else {
                ApiResult(error = "Timed out after 30s. Check your connection and retry.")
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Throwable) {
            ApiResult(error = e.message ?: "Network error")
        }
    }
    return result
}
