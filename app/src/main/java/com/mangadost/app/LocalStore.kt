package com.mangadost.app

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.provider.OpenableColumns
import androidx.compose.runtime.mutableStateListOf
import java.io.ByteArrayOutputStream
import java.util.zip.ZipInputStream

data class LocalBook(val name: String, val uris: List<Uri>, val archive: Boolean)

object LocalBooks {
    val books = mutableStateListOf<LocalBook>()
}

object LocalStore {
    fun displayName(ctx: Context, uri: Uri): String {
        ctx.contentResolver.query(uri, null, null, null, null)?.use { c ->
            if (c.moveToFirst()) {
                val idx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (idx >= 0) {
                    val n = c.getString(idx)
                    if (!n.isNullOrBlank()) return n
                }
            }
        }
        return uri.lastPathSegment ?: "file"
    }

    fun isArchive(name: String): Boolean {
        val n = name.lowercase()
        return n.endsWith(".cbz") || n.endsWith(".zip")
    }

    fun loadPages(ctx: Context, book: LocalBook): List<Bitmap> {
        return if (book.archive) loadZip(ctx, book.uris.first()) else book.uris.flatMap { loadImage(ctx, it) }
    }

    private fun loadImage(ctx: Context, uri: Uri): List<Bitmap> {
        val bytes = ctx.contentResolver.openInputStream(uri)?.use { it.readBytes() } ?: return emptyList()
        val bmp = decodeScaled(bytes)
        return if (bmp != null) listOf(bmp) else emptyList()
    }

    private fun loadZip(ctx: Context, uri: Uri): List<Bitmap> {
        val result = ArrayList<Bitmap>()
        val entries = ArrayList<Pair<String, ByteArray>>()
        ctx.contentResolver.openInputStream(uri)?.use { input ->
            ZipInputStream(input.buffered()).use { zis ->
                var entry = zis.nextEntry
                while (entry != null) {
                    val n = entry.name.lowercase()
                    if (!entry.isDirectory && (n.endsWith(".jpg") || n.endsWith(".jpeg") || n.endsWith(".png") || n.endsWith(".webp"))) {
                        val out = ByteArrayOutputStream()
                        zis.copyTo(out)
                        entries.add(entry.name to out.toByteArray())
                    }
                    entry = zis.nextEntry
                }
            }
        }
        entries.sortBy { it.first }
        for (e in entries) {
            val bmp = decodeScaled(e.second)
            if (bmp != null) result.add(bmp)
        }
        return result
    }

    private fun decodeScaled(bytes: ByteArray): Bitmap? {
        val bounds = BitmapFactory.Options()
        bounds.inJustDecodeBounds = true
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        if (bounds.outWidth <= 0) return null
        var sample = 1
        while (bounds.outWidth / sample > 1400) sample *= 2
        val opts = BitmapFactory.Options()
        opts.inSampleSize = sample
        return BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts)
    }
}
