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
        // Peek the first bytes (never consumes the source) for the ISO-BMFF "ftyp" brand box.
        val header = try {
            val peek = result.source.source().peek()
            String(peek.readByteArray(64), Charsets.ISO_8859_1)
        } catch (e: Exception) {
            ""
        }
        val mime = result.mimeType.orEmpty()
        val looksAvif = mime.contains("avif", ignoreCase = true) ||
            header.contains("ftypavif") ||
            header.contains("ftypavis") ||
            header.contains("ftypmif1")
        if (!looksAvif) return null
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
            // The AOM decoder needs a DIRECT ByteBuffer (JNI GetDirectBufferAddress).
            val buffer = ByteBuffer.allocateDirect(bytes.size)
            buffer.put(bytes)
            buffer.rewind()
            val info = AvifDecoder.Info()
            if (!AvifDecoder.getInfo(buffer, bytes.size, info) || info.width <= 0 || info.height <= 0) {
                return@withContext null
            }
            val bitmap = Bitmap.createBitmap(info.width, info.height, Bitmap.Config.ARGB_8888)
            buffer.rewind()
            val ok = AvifDecoder.decode(buffer, bytes.size, bitmap)
            if (!ok) null else DecodeResult(BitmapDrawable(options.context.resources, bitmap), false)
        } catch (e: Exception) {
            null
        }
    }
}
