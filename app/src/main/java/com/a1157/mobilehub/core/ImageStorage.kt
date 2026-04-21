package com.a1157.mobilehub.core

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.exifinterface.media.ExifInterface
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID

enum class ImageQuality(
    val maxDimension: Int,
    val jpegQuality: Int,
) {
    HIGH(2100, 90),
    MEDIUM(1600, 80), // Default: balance size and quality
    LOW(1024, 75),
}

/**
 * Stores journal images in app internal storage so we don't depend on transient
 * `content://` URI permissions returned by the photo picker.
 */
class ImageStorage(context: Context) {
    private val appContext = context.applicationContext

    private val imageDir: File
        get() = File(appContext.filesDir, "journal_images").also { it.mkdirs() }

    private val thumbDir: File
        get() = File(appContext.filesDir, "journal_thumbs").also { it.mkdirs() }

    /**
     * Copy a source image URI into internal storage with compression + EXIF orientation fix.
     *
     * @return absolute path of the stored JPEG file
     */
    suspend fun saveImage(
        sourceUri: Uri,
        quality: ImageQuality = ImageQuality.MEDIUM,
    ): String = withContext(Dispatchers.IO) {
        val fileName = "journal_${UUID.randomUUID()}.jpg"
        val destFile = File(imageDir, fileName)
        val thumbFile = File(thumbDir, fileName)

        // 1) Read bounds
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        appContext.contentResolver.openInputStream(sourceUri)?.use {
            BitmapFactory.decodeStream(it, null, bounds)
        } ?: throw IllegalStateException("Unable to open image stream")

        // 2) Decode with sampling
        val inSampleSize = calculateInSampleSize(bounds.outWidth, bounds.outHeight, quality.maxDimension)
        val decodeOptions = BitmapFactory.Options().apply { this.inSampleSize = inSampleSize }
        val decoded = appContext.contentResolver.openInputStream(sourceUri)?.use {
            BitmapFactory.decodeStream(it, null, decodeOptions)
        } ?: throw IllegalStateException("Unable to decode image")

        // 3) Fix EXIF orientation and scale down if still larger than maxDimension.
        val oriented = correctExifOrientation(sourceUri, decoded)
        val mainBitmap = scaleDownTo(oriented, quality.maxDimension)

        // 4) Write main JPEG.
        destFile.outputStream().use { out ->
            mainBitmap.compress(Bitmap.CompressFormat.JPEG, quality.jpegQuality, out)
        }

        // 5) Write thumbnail JPEG (for list rendering).
        val thumbBitmap = scaleDownTo(mainBitmap, 240)
        thumbFile.outputStream().use { out ->
            thumbBitmap.compress(Bitmap.CompressFormat.JPEG, 70, out)
        }

        // Cleanup temporary bitmaps (avoid recycling shared instance).
        if (thumbBitmap !== mainBitmap) thumbBitmap.recycle()
        if (mainBitmap !== oriented) mainBitmap.recycle()
        if (oriented !== decoded) oriented.recycle()
        decoded.recycle()

        destFile.absolutePath
    }

    fun thumbnailPath(imagePath: String): String {
        val name = File(imagePath).name
        val thumb = File(thumbDir, name)
        return if (thumb.exists()) thumb.absolutePath else imagePath
    }

    fun deleteImage(path: String) {
        runCatching {
            val imageDirCanonical = imageDir.canonicalFile
            val thumbDirCanonical = thumbDir.canonicalFile

            val file = File(path)
            val canonical = file.canonicalFile
            val parent = canonical.parentFile
            val isManaged = parent == imageDirCanonical || parent == thumbDirCanonical
            if (!isManaged) return@runCatching

            val name = canonical.name
            File(imageDirCanonical, name).delete()
            File(thumbDirCanonical, name).delete()
        }
    }

    fun managedPath(fileName: String): String {
        return File(imageDir, fileName).absolutePath
    }

    fun listManagedImageNames(): Set<String> {
        return imageDir.listFiles()
            ?.filter { it.isFile }
            ?.map { it.name }
            ?.toSet()
            ?: emptySet()
    }

    suspend fun restoreImage(fileName: String, bytes: ByteArray): String = withContext(Dispatchers.IO) {
        val destFile = File(imageDir, fileName)
        destFile.outputStream().use { it.write(bytes) }

        val decoded = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
            ?: throw IllegalStateException("Unable to decode restored image")
        val thumbBitmap = scaleDownTo(decoded, 240)
        File(thumbDir, fileName).outputStream().use { out ->
            thumbBitmap.compress(Bitmap.CompressFormat.JPEG, 70, out)
        }
        if (thumbBitmap !== decoded) thumbBitmap.recycle()
        decoded.recycle()
        destFile.absolutePath
    }

    fun deleteManagedImagesExcept(keepFileNames: Set<String>) {
        imageDir.listFiles()?.forEach { file ->
            if (file.isFile && file.name !in keepFileNames) {
                file.delete()
            }
        }
        thumbDir.listFiles()?.forEach { file ->
            if (file.isFile && file.name !in keepFileNames) {
                file.delete()
            }
        }
    }

    private fun calculateInSampleSize(
        width: Int,
        height: Int,
        maxDim: Int,
    ): Int {
        if (width <= 0 || height <= 0) return 1
        val larger = maxOf(width, height)
        var inSampleSize = 1
        if (larger > maxDim) {
            while (larger / inSampleSize > maxDim * 2) {
                inSampleSize *= 2
            }
        }
        return inSampleSize
    }

    private fun scaleDownTo(bitmap: Bitmap, maxDim: Int): Bitmap {
        val larger = maxOf(bitmap.width, bitmap.height)
        if (larger <= maxDim) return bitmap
        val ratio = maxDim.toFloat() / larger.toFloat()
        val w = (bitmap.width * ratio).toInt().coerceAtLeast(1)
        val h = (bitmap.height * ratio).toInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(bitmap, w, h, true)
    }

    /**
     * Apply EXIF orientation to decoded bitmap (photo picker images may keep orientation in EXIF only).
     */
    private fun correctExifOrientation(sourceUri: Uri, bitmap: Bitmap): Bitmap {
        val exif = runCatching {
            appContext.contentResolver.openInputStream(sourceUri)?.use { ExifInterface(it) }
        }.getOrNull() ?: return bitmap

        val orientation = exif.getAttributeInt(
            ExifInterface.TAG_ORIENTATION,
            ExifInterface.ORIENTATION_NORMAL,
        )
        val matrix = android.graphics.Matrix()
        when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
            ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
            ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.preScale(-1f, 1f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.preScale(1f, -1f)
            else -> return bitmap
        }

        val rotated = Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
        if (rotated !== bitmap) bitmap.recycle()
        return rotated
    }
}
