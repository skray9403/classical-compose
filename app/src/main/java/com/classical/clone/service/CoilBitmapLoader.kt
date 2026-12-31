package com.classical.clone.service

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import androidx.annotation.OptIn
import androidx.core.graphics.drawable.toBitmap
import androidx.media3.common.util.BitmapLoader
import androidx.media3.common.util.UnstableApi
import coil.imageLoader
import coil.request.CachePolicy
import coil.request.ImageRequest
import coil.size.Precision
import coil.size.Size
import com.google.common.util.concurrent.ListenableFuture
import com.google.common.util.concurrent.SettableFuture
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/**
 * Ported directly from PixelMusic (https://github.com/ianshulyadav/PixelMusic, GPL-3.0).
 * Loads notification / lock-screen / Android Auto artwork via Coil without hardware bitmaps.
 */
@OptIn(UnstableApi::class)
class CoilBitmapLoader(
    private val context: Context,
    private val scope: CoroutineScope,
) : BitmapLoader {

    companion object {
        private const val MAX_NOTIFICATION_ARTWORK_SIZE_PX = 1024
    }

    override fun supportsMimeType(mimeType: String): Boolean {
        return mimeType.startsWith("image/")
    }

    override fun loadBitmap(uri: Uri): ListenableFuture<Bitmap> = loadBitmapInternal(uri)

    override fun decodeBitmap(data: ByteArray): ListenableFuture<Bitmap> = loadBitmapInternal(data)

    private fun loadBitmapInternal(data: Any): ListenableFuture<Bitmap> {
        val future = SettableFuture.create<Bitmap>()
        scope.launch {
            try {
                val request = ImageRequest.Builder(context)
                    .data(data)
                    .size(Size(MAX_NOTIFICATION_ARTWORK_SIZE_PX, MAX_NOTIFICATION_ARTWORK_SIZE_PX))
                    .precision(Precision.INEXACT)
                    .allowHardware(false)
                    .memoryCachePolicy(CachePolicy.ENABLED)
                    .build()
                val result = context.imageLoader.execute(request)
                val drawable = result.drawable
                if (drawable != null) {
                    future.set(drawable.toBitmap())
                } else {
                    future.setException(IllegalStateException("Coil returned null drawable for $data"))
                }
            } catch (t: Throwable) {
                future.setException(t)
            }
        }
        return future
    }
}
