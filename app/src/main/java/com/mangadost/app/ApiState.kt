package com.mangadost.app

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue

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
            ApiResult(data = load())
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Throwable) {
            ApiResult(error = e.message ?: "Network error")
        }
    }
    return result
}
