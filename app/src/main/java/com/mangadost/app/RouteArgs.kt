package com.mangadost.app

import java.net.URLEncoder

/**
 * Encodes an id for safe use inside a Compose Navigation route.
 * Manga / chapter ids can be URLs (kotatsu-parsers sources), and raw slashes break NavHost routes.
 * Destinations receive the value after NavHost decodes it once, i.e. the original id again.
 */
fun routeArg(value: String): String = URLEncoder.encode(value, "UTF-8")
