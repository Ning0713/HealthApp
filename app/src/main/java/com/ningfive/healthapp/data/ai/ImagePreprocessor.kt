package com.ningfive.healthapp.data.ai

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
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
        runCatching { if (!file.exists()) file.createNewFile() }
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

    /**
     * Decodes any camera/gallery URI (JPEG, PNG, WebP, HEIC/HEIF, Ultra HDR) into a right-side-up
     * software Bitmap scaled so its longest edge is <= [maxEdgePx].
     */
    suspend fun decodeNormalizedBitmap(
        context: Context,
        uri: Uri,
        maxEdgePx: Int = 1024
    ): Result<Bitmap> = withContext(Dispatchers.IO) {
        runCatching {
            val primary = runCatching { decodeWithImageDecoder(context, uri, maxEdgePx) }.getOrNull()
            primary ?: decodeWithBitmapFactory(context, uri, maxEdgePx)
        }
    }

    suspend fun encodeUriToDataUrl(
        context: Context,
        uri: Uri,
        maxEdgePx: Int = 1024,
        jpegQuality: Int = 82
    ): Result<EncodedImageResult> = withContext(Dispatchers.IO) {
        runCatching {
            val bitmap = decodeNormalizedBitmap(context, uri, maxEdgePx).getOrThrow()
            try {
                val output = ByteArrayOutputStream()
                val ok = bitmap.compress(
                    Bitmap.CompressFormat.JPEG,
                    jpegQuality.coerceIn(50, 95),
                    output
                )
                if (!ok) {
                    throw IllegalStateException("JPEG 压缩编码失败")
                }
                val jpegBytes = output.toByteArray()
                if (jpegBytes.isEmpty()) {
                    throw IllegalStateException("生成的图片数据为空")
                }
                val base64 = Base64.encodeToString(jpegBytes, Base64.NO_WRAP)
                EncodedImageResult(
                    dataUrl = "data:image/jpeg;base64,$base64",
                    width = bitmap.width,
                    height = bitmap.height,
                    sizeBytes = jpegBytes.size
                )
            } finally {
                bitmap.recycle()
            }
        }
    }

    private fun decodeWithImageDecoder(
        context: Context,
        uri: Uri,
        maxEdgePx: Int
    ): Bitmap {
        val source = ImageDecoder.createSource(context.contentResolver, uri)
        return ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
            decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            decoder.isMutableRequired = false
            val (dstW, dstH) = computeTargetDimensions(info.size.width, info.size.height, maxEdgePx)
            decoder.setTargetSize(dstW, dstH)
        }
    }

    private fun decodeWithBitmapFactory(
        context: Context,
        uri: Uri,
        maxEdgePx: Int
    ): Bitmap {
        val resolver = context.contentResolver

        val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        val boundsStream = resolver.openInputStream(uri)
            ?: throw IllegalStateException("无法打开图片流")
        boundsStream.use { stream ->
            // Note: decodeStream intentionally returns null when inJustDecodeBounds = true
            BitmapFactory.decodeStream(stream, null, boundsOpts)
        }

        val rawW = boundsOpts.outWidth
        val rawH = boundsOpts.outHeight
        if (rawW <= 0 || rawH <= 0) {
            throw IllegalStateException("图片尺寸无效或格式不支持")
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
        return bitmap
    }

    internal fun computeTargetDimensions(
        srcWidth: Int,
        srcHeight: Int,
        maxEdgePx: Int
    ): Pair<Int, Int> {
        if (srcWidth <= 0 || srcHeight <= 0) return maxEdgePx to maxEdgePx
        val longest = max(srcWidth, srcHeight)
        if (longest <= maxEdgePx) return srcWidth to srcHeight
        val ratio = maxEdgePx.toFloat() / longest.toFloat()
        val dstW = (srcWidth * ratio).roundToInt().coerceAtLeast(1)
        val dstH = (srcHeight * ratio).roundToInt().coerceAtLeast(1)
        return dstW to dstH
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
        val (dstW, dstH) = computeTargetDimensions(src.width, src.height, maxEdgePx)
        if (dstW == src.width && dstH == src.height) return src
        val scaled = Bitmap.createScaledBitmap(src, dstW, dstH, true)
        if (scaled !== src) src.recycle()
        return scaled
    }
}
