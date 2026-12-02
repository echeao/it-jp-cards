package com.example.data

import android.content.ContentResolver
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream

data class EncodedImagePayload(
    val base64Data: String,
    val mimeType: String,
    val widthPx: Int,
    val heightPx: Int,
    val byteSize: Int,
)

/**
 * 零三方依赖的图片安全缩放与 JPEG Base64 编码器。
 * 供「拍照 / 相册截屏识图制卡」与外部图片分享直达 Gemini 多模态接口使用：
 * - 两阶段解码（先读边界再按 2 的幂次降采样），防止超高分辨率截图引发 OOM；
 * - 统一缩放至长边不超过 1600px 并自适应压制体积，确保移动端上传迅速稳定。
 */
object ImagePayloadEncoder {

    const val DEFAULT_MAX_LONG_EDGE_PX = 1600
    const val DEFAULT_JPEG_QUALITY = 84
    const val FALLBACK_JPEG_QUALITY = 68
    const val MAX_ENCODED_RAW_BYTES = 2_800_000 // ~2.8 MB JPEG (~3.7 MB Base64)

    fun computeInSampleSize(
        rawWidth: Int,
        rawHeight: Int,
        maxLongEdgePx: Int = DEFAULT_MAX_LONG_EDGE_PX,
    ): Int {
        if (rawWidth <= 0 || rawHeight <= 0 || maxLongEdgePx <= 0) return 1
        val longEdge = maxOf(rawWidth, rawHeight)
        var sampleSize = 1
        while (longEdge / (sampleSize * 2) >= maxLongEdgePx) {
            sampleSize *= 2
        }
        return sampleSize.coerceAtLeast(1)
    }

    suspend fun encodeUriToJpegBase64(
        contentResolver: ContentResolver,
        uri: Uri,
        maxLongEdgePx: Int = DEFAULT_MAX_LONG_EDGE_PX,
    ): Result<EncodedImagePayload> = withContext(Dispatchers.IO) {
        runCatching {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, bounds)
            } ?: throw IllegalStateException("无法读取所选图片文件")

            val rawWidth = bounds.outWidth
            val rawHeight = bounds.outHeight
            if (rawWidth <= 0 || rawHeight <= 0) {
                throw IllegalStateException("图片格式无效或无法解码")
            }

            val decodeOpts = BitmapFactory.Options().apply {
                inSampleSize = computeInSampleSize(rawWidth, rawHeight, maxLongEdgePx)
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            val decoded = contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, decodeOpts)
            } ?: throw IllegalStateException("无法解码所选图片")

            val scaledBitmap = scaleDownIfNeeded(decoded, maxLongEdgePx)
            try {
                var jpegBytes = compressJpeg(scaledBitmap, DEFAULT_JPEG_QUALITY)
                if (jpegBytes.size > MAX_ENCODED_RAW_BYTES) {
                    jpegBytes = compressJpeg(scaledBitmap, FALLBACK_JPEG_QUALITY)
                }
                if (jpegBytes.isEmpty()) {
                    throw IllegalStateException("图片压缩失败")
                }
                val base64 = Base64.encodeToString(jpegBytes, Base64.NO_WRAP)
                EncodedImagePayload(
                    base64Data = base64,
                    mimeType = "image/jpeg",
                    widthPx = scaledBitmap.width,
                    heightPx = scaledBitmap.height,
                    byteSize = jpegBytes.size,
                )
            } finally {
                if (scaledBitmap !== decoded) {
                    scaledBitmap.recycle()
                }
                decoded.recycle()
            }
        }
    }

    private fun scaleDownIfNeeded(bitmap: Bitmap, maxLongEdgePx: Int): Bitmap {
        val longEdge = maxOf(bitmap.width, bitmap.height)
        if (longEdge <= maxLongEdgePx || maxLongEdgePx <= 0) return bitmap
        val ratio = maxLongEdgePx.toFloat() / longEdge.toFloat()
        val targetWidth = (bitmap.width * ratio).toInt().coerceAtLeast(1)
        val targetHeight = (bitmap.height * ratio).toInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(bitmap, targetWidth, targetHeight, true)
    }

    private fun compressJpeg(bitmap: Bitmap, quality: Int): ByteArray {
        val output = ByteArrayOutputStream()
        bitmap.compress(Bitmap.CompressFormat.JPEG, quality.coerceIn(50, 95), output)
        return output.toByteArray()
    }
}
