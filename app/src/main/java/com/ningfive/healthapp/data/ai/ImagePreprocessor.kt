package com.ningfive.healthapp.data.ai

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import android.util.Base64
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import kotlin.math.max
import kotlin.math.roundToInt

data class EncodedImageResult(
    val dataUrl: String,
    val width: Int,
    val height: Int,
    val sizeBytes: Int
)

object ImagePreprocessor {

    private const val CAPTURE_DIR = "ai_captures"

    fun createTempCaptureUri(context: Context): Uri {
        val dir = File(context.cacheDir, CAPTURE_DIR).apply { mkdirs() }
        cleanupOldCaptures(dir)
        val file = File(dir, "capture_${System.currentTimeMillis()}.jpg")
        return FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
    }

    private fun cleanupOldCaptures(dir: File) {
        val cutoff = System.currentTimeMillis() - 3600_000L
        dir.listFiles()?.forEach { f ->
            if (f.isFile && f.lastModified() < cutoff) {
                runCatching { f.delete() }
            }
        }
    }

    suspend fun encodeUriToDataUrl(
        context: Context,
        uri: Uri,
        maxEdgePx: Int = 1024,
        jpegQuality: Int = 82
    ): Result<EncodedImageResult> = withContext(Dispatchers.IO) {
        runCatching {
            val resolver = context.contentResolver

            val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            resolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, boundsOpts)
            } ?: throw IllegalStateException("无法读取所选图片")

            val rawW = boundsOpts.outWidth
            val rawH = boundsOpts.outHeight
            if (rawW <= 0 || rawH <= 0) {
                throw IllegalStateException("图片格式无法解析")
            }

            var inSampleSize = 1
            while (max(rawW / inSampleSize, rawH / inSampleSize) > maxEdgePx * 2) {
                inSampleSize *= 2
            }

            val decodeOpts = BitmapFactory.Options().apply {
                this.inSampleSize = inSampleSize
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            var bitmap = resolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, decodeOpts)
            } ?: throw IllegalStateException("图片解码失败")

            val orientation = resolver.openInputStream(uri)?.use { stream ->
                runCatching {
                    ExifInterface(stream).getAttributeInt(
                        ExifInterface.TAG_ORIENTATION,
                        ExifInterface.ORIENTATION_NORMAL
                    )
                }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)
            } ?: ExifInterface.ORIENTATION_NORMAL

            bitmap = applyExifOrientation(bitmap, orientation)
            bitmap = scaleDownIfNeeded(bitmap, maxEdgePx)

            val output = ByteArrayOutputStream()
            bitmap.compress(Bitmap.CompressFormat.JPEG, jpegQuality.coerceIn(50, 95), output)
            val jpegBytes = output.toByteArray()
            val finalW = bitmap.width
            val finalH = bitmap.height
            bitmap.recycle()

            val base64 = Base64.encodeToString(jpegBytes, Base64.NO_WRAP)
            EncodedImageResult(
                dataUrl = "data:image/jpeg;base64,$base64",
                width = finalW,
                height = finalH,
                sizeBytes = jpegBytes.size
            )
        }
    }

    private fun applyExifOrientation(src: Bitmap, orientation: Int): Bitmap {
        val matrix = Matrix()
        when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
            ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
            ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.postScale(-1f, 1f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.postScale(1f, -1f)
            else -> return src
        }
        val rotated = Bitmap.createBitmap(src, 0, 0, src.width, src.height, matrix, true)
        if (rotated !== src) src.recycle()
        return rotated
    }

    private fun scaleDownIfNeeded(src: Bitmap, maxEdgePx: Int): Bitmap {
        val longest = max(src.width, src.height)
        if (longest <= maxEdgePx) return src
        val ratio = maxEdgePx.toFloat() / longest.toFloat()
        val dstW = (src.width * ratio).roundToInt().coerceAtLeast(1)
        val dstH = (src.height * ratio).roundToInt().coerceAtLeast(1)
        val scaled = Bitmap.createScaledBitmap(src, dstW, dstH, true)
        if (scaled !== src) src.recycle()
        return scaled
    }
}
