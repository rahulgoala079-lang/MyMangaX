package com.mangadost.app

import android.graphics.Bitmap
import android.graphics.drawable.BitmapDrawable
import coil.ImageLoader
import coil.decode.DecodeResult
import coil.decode.Decoder
import coil.fetch.SourceResult
import coil.request.Options
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.aomedia.avif.android.AvifDecoder
import java.nio.ByteBuffer

/**
 * Coil decoder for AVIF images. Atsu chapter pages are served as .avif, which Android's
 * BitmapFactory cannot decode on older releases - Google's AOM AVIF decoder handles them everywhere.
 */
class AvifImageDecoderFactory : Decoder.Factory {
    override fun create(result: SourceResult, options: Options, imageLoader: ImageLoader): Decoder? {
        // Only claim AVIF streams: peek the first bytes (never consume the source) for the ftyp box.
        val isAvif = try {
            val peek = result.source.source().peek()
            val header = String(peek.readByteArray(32), Charsets.ISO_8859_1)
            header.contains("ftypavif") || header.contains("ftypavis")
        } catch (e: Exception) {
            false
        }
        if (!isAvif) return null
        return AvifImageDecoder(result, options)
    }
}

private class AvifImageDecoder(
    private val result: SourceResult,
    private val options: Options,
) : Decoder {

    override suspend fun decode(): DecodeResult? = withContext(Dispatchers.IO) {
        try {
            val bytes = result.source.source().readByteArray()
            // The AOM decoder needs a direct ByteBuffer.
            val buffer = ByteBuffer.allocateDirect(bytes.size)
            buffer.put(bytes)
            buffer.flip()
            val decoder = AvifDecoder.create(buffer) ?: return@withContext null
            val width = decoder.width
            val height = decoder.height
            decoder.release()
            buffer.rewind()
            val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
            val ok = AvifDecoder.decode(buffer, 1, bitmap)
            if (!ok) null else DecodeResult(BitmapDrawable(options.context.resources, bitmap), false)
        } catch (e: Exception) {
            null
        }
    }
}
