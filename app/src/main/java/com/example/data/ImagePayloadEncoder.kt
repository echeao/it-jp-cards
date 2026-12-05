package com.example.data

import android.content.ContentResolver
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import android.util.Base64
import androidx.annotation.RequiresApi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import kotlin.math.roundToInt
import kotlin.math.sqrt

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
 * - 双轨解码：Android 9+（API 28+）优先使用原生 [ImageDecoder]（单次读流、自动校正 EXIF 旋转、支持 HEIC/WebP）；
 *   Android 7–8（API 24–27）或兼容场景回落至两阶段 [BitmapFactory] 降采样解码，防 OOM；
 * - 智能尺寸适配：常规图片长边上限 1600px，超长滚动截屏（长宽比 > 2.5）按像素预算缩放且长边放宽至 3200px，保留日语假名清晰度；
 * - 透明通道白底填充：避免透明 PNG 在转 JPEG 时深色文字与黑底糊死；
 * - 阶梯 JPEG 质量自适应压缩（84 → 68 → 55）确保上传体积稳定受控。
 */
object ImagePayloadEncoder {

    const val DEFAULT_MAX_LONG_EDGE_PX = 1600
    const val TALL_SCREENSHOT_ASPECT_RATIO = 2.5f
    const val DEFAULT_JPEG_QUALITY = 84
    const val FALLBACK_JPEG_QUALITY = 68
    const val MIN_JPEG_QUALITY = 55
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

    /**
     * 计算兼顾清晰度与上传体积的目标宽高：
     * - 常规比例图片（长宽比 <= 2.5）：长边不超过 [maxLongEdgePx]（默认 1600px）；
     * - 超长滚动截屏（长宽比 > 2.5）：按总像素预算（<= maxLongEdgePx²，默认 2,560,000 px）缩放，
     *   且长边上限放宽至 [maxLongEdgePx] * 2（默认 3200px），防止短边被过度压缩导致日语汉字/假名模糊。
     */
    fun computeTargetSize(
        rawWidth: Int,
        rawHeight: Int,
        maxLongEdgePx: Int = DEFAULT_MAX_LONG_EDGE_PX,
    ): Pair<Int, Int> {
        if (rawWidth <= 0 || rawHeight <= 0) return 1 to 1
        if (maxLongEdgePx <= 0) return rawWidth to rawHeight

        val longEdge = maxOf(rawWidth, rawHeight)
        val shortEdge = minOf(rawWidth, rawHeight).coerceAtLeast(1)
        val aspectRatio = longEdge.toFloat() / shortEdge.toFloat()

        val scale = if (aspectRatio > TALL_SCREENSHOT_ASPECT_RATIO) {
            val maxPixels = maxLongEdgePx.toLong() * maxLongEdgePx.toLong()
            val rawPixels = rawWidth.toLong() * rawHeight.toLong()
            val pixelScale = if (rawPixels > maxPixels) {
                sqrt(maxPixels.toDouble() / rawPixels.toDouble())
            } else {
                1.0
            }
            val tallLongEdgeLimit = maxLongEdgePx.toLong() * 2L
            val longEdgeScale = if (longEdge > tallLongEdgeLimit) {
                tallLongEdgeLimit.toDouble() / longEdge.toDouble()
            } else {
                1.0
            }
            minOf(1.0, pixelScale, longEdgeScale)
        } else {
            if (longEdge <= maxLongEdgePx) {
                1.0
            } else {
                maxLongEdgePx.toDouble() / longEdge.toDouble()
            }
        }

        if (scale >= 1.0) return rawWidth to rawHeight
        val targetWidth = (rawWidth * scale).roundToInt().coerceAtLeast(1)
        val targetHeight = (rawHeight * scale).roundToInt().coerceAtLeast(1)
        return targetWidth to targetHeight
    }

    suspend fun encodeUriToJpegBase64(
        contentResolver: ContentResolver,
        uri: Uri,
        maxLongEdgePx: Int = DEFAULT_MAX_LONG_EDGE_PX,
    ): Result<EncodedImagePayload> = withContext(Dispatchers.IO) {
        runCatching {
            val decoded = decodeBitmap(contentResolver, uri, maxLongEdgePx)
            var scaledBitmap: Bitmap? = null
            var jpegInputBitmap: Bitmap? = null
            try {
                val (targetWidth, targetHeight) = computeTargetSize(
                    rawWidth = decoded.width,
                    rawHeight = decoded.height,
                    maxLongEdgePx = maxLongEdgePx,
                )
                scaledBitmap = if (decoded.width > targetWidth || decoded.height > targetHeight) {
                    Bitmap.createScaledBitmap(decoded, targetWidth, targetHeight, true)
                } else {
                    decoded
                }
                jpegInputBitmap = flattenAlphaOnWhiteIfNeeded(scaledBitmap)
                val jpegBytes = compressWithAdaptiveQuality(jpegInputBitmap)
                if (jpegBytes.isEmpty()) {
                    throw IllegalStateException("图片压缩失败")
                }
                val base64 = Base64.encodeToString(jpegBytes, Base64.NO_WRAP)
                EncodedImagePayload(
                    base64Data = base64,
                    mimeType = "image/jpeg",
                    widthPx = jpegInputBitmap.width,
                    heightPx = jpegInputBitmap.height,
                    byteSize = jpegBytes.size,
                )
            } finally {
                if (jpegInputBitmap != null && jpegInputBitmap !== scaledBitmap && jpegInputBitmap !== decoded) {
                    jpegInputBitmap.recycle()
                }
                if (scaledBitmap != null && scaledBitmap !== decoded) {
                    scaledBitmap.recycle()
                }
                decoded.recycle()
            }
        }
    }

    private fun decodeBitmap(
        contentResolver: ContentResolver,
        uri: Uri,
        maxLongEdgePx: Int,
    ): Bitmap {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val imageDecoderResult = runCatching {
                decodeWithImageDecoder(contentResolver, uri, maxLongEdgePx)
            }
            imageDecoderResult.getOrNull()?.let { return it }
            // 若 ImageDecoder 在特定内容提供器或兼容环境下失败，回落至修复后的 BitmapFactory 两阶段解码
        }
        return decodeWithBitmapFactory(contentResolver, uri, maxLongEdgePx)
    }

    @RequiresApi(Build.VERSION_CODES.P)
    private fun decodeWithImageDecoder(
        contentResolver: ContentResolver,
        uri: Uri,
        maxLongEdgePx: Int,
    ): Bitmap {
        val source = ImageDecoder.createSource(contentResolver, uri)
        return ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
            decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            val rawWidth = info.size.width
            val rawHeight = info.size.height
            if (rawWidth > 0 && rawHeight > 0) {
                val (targetW, targetH) = computeTargetSize(rawWidth, rawHeight, maxLongEdgePx)
                if (targetW < rawWidth || targetH < rawHeight) {
                    decoder.setTargetSize(targetW, targetH)
                }
            }
        }
    }

    internal fun decodeWithBitmapFactory(
        contentResolver: ContentResolver,
        uri: Uri,
        maxLongEdgePx: Int,
    ): Bitmap {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        val boundsStream = contentResolver.openInputStream(uri)
            ?: throw IllegalStateException("无法读取所选图片文件")
        boundsStream.use { stream ->
            BitmapFactory.decodeStream(stream, null, bounds)
        }

        val rawWidth = bounds.outWidth
        val rawHeight = bounds.outHeight
        if (rawWidth <= 0 || rawHeight <= 0) {
            throw IllegalStateException("图片格式无效或无法解码")
        }

        val (targetW, targetH) = computeTargetSize(rawWidth, rawHeight, maxLongEdgePx)
        val decodeOpts = BitmapFactory.Options().apply {
            inSampleSize = computeInSampleSize(rawWidth, rawHeight, maxOf(targetW, targetH))
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        val decodeStream = contentResolver.openInputStream(uri)
            ?: throw IllegalStateException("无法读取所选图片文件")
        return decodeStream.use { stream ->
            BitmapFactory.decodeStream(stream, null, decodeOpts)
        } ?: throw IllegalStateException("无法解码所选图片")
    }

    /**
     * 将含 Alpha 通道的位图合成至纯白底色，防止透明 PNG/WebP 转 JPEG 时透明背景变黑。
     * 兼容部分解码器或测试环境对 ARGB_8888 位图误报 hasAlpha() == false 的情况。
     */
    internal fun flattenAlphaOnWhiteIfNeeded(bitmap: Bitmap): Bitmap {
        if (!bitmap.hasAlpha() && bitmap.config != Bitmap.Config.ARGB_8888) return bitmap
        val flattened = Bitmap.createBitmap(
            bitmap.width.coerceAtLeast(1),
            bitmap.height.coerceAtLeast(1),
            Bitmap.Config.ARGB_8888,
        )
        val canvas = Canvas(flattened)
        canvas.drawColor(Color.WHITE)
        canvas.drawBitmap(bitmap, 0f, 0f, null)
        return flattened
    }

    private fun compressWithAdaptiveQuality(bitmap: Bitmap): ByteArray {
        val qualities = intArrayOf(DEFAULT_JPEG_QUALITY, FALLBACK_JPEG_QUALITY, MIN_JPEG_QUALITY)
        var lastBytes = ByteArray(0)
        for (quality in qualities) {
            lastBytes = compressJpeg(bitmap, quality)
            if (lastBytes.size <= MAX_ENCODED_RAW_BYTES) {
                return lastBytes
            }
        }
        return lastBytes
    }

    private fun compressJpeg(bitmap: Bitmap, quality: Int): ByteArray {
        val output = ByteArrayOutputStream()
        bitmap.compress(Bitmap.CompressFormat.JPEG, quality.coerceIn(50, 95), output)
        return output.toByteArray()
    }
}
