package com.chhavi.core.camera

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

class MediaStoreImageSaver(private val context: Context) {
    fun saveJpeg(
        jpegBytes: ByteArray,
        width: Int,
        height: Int,
        rotationDegrees: Int,
        quality: Int = 96,
        aspectRatioMode: AspectRatioMode = AspectRatioMode.RATIO_4_3,
    ): Result<Uri> = runCatching {
        val timestamp = System.currentTimeMillis()
        val displayName = "CHHAVI_${SimpleDateFormat("yyyyMMdd_HHmmss_SSS", Locale.US).format(Date(timestamp))}.jpg"
        val finalBitmap = BitmapFactory.decodeByteArray(jpegBytes, 0, jpegBytes.size)
        val finalWidth = finalBitmap?.let {
            val ratio = aspectRatioMode.width.toFloat() / aspectRatioMode.height
            if (it.width.toFloat() / it.height > ratio) (it.height * ratio).toInt() else it.width
        } ?: width
        val finalHeight = finalBitmap?.let {
            val ratio = aspectRatioMode.width.toFloat() / aspectRatioMode.height
            if (it.width.toFloat() / it.height > ratio) it.height else (it.width / ratio).toInt()
        } ?: height
        finalBitmap?.recycle()
        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, displayName)
            put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
            put(MediaStore.Images.Media.DATE_ADDED, timestamp / 1000)
            put(MediaStore.Images.Media.DATE_TAKEN, timestamp)
            put(MediaStore.Images.Media.WIDTH, finalWidth)
            put(MediaStore.Images.Media.HEIGHT, finalHeight)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                put(MediaStore.Images.Media.RELATIVE_PATH, "Pictures/Chhavi")
                put(MediaStore.Images.Media.IS_PENDING, 1)
            }
        }

        val uri = context.contentResolver.insert(
            MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
            values,
        ) ?: throw IllegalStateException("Unable to create a MediaStore image.")

        context.contentResolver.openOutputStream(uri, "w")?.use { output ->
            val oriented = orientJpeg(jpegBytes, rotationDegrees)
            val finalBytes = cropJpegToAspectRatio(oriented, aspectRatioMode)
            output.write(finalBytes)
        } ?: throw IllegalStateException("Unable to open image output stream.")

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            values.clear()
            values.put(MediaStore.Images.Media.IS_PENDING, 0)
            context.contentResolver.update(uri, values, null, null)
        }
        writeExifBestEffort(uri, timestamp)
        uri
    }

    private fun orientJpeg(bytes: ByteArray, rotationDegrees: Int): ByteArray {
        if (rotationDegrees == 0) return bytes
        val bitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.size) ?: return bytes
        val matrix = Matrix().apply { postRotate(rotationDegrees.toFloat()) }
        val oriented = Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
        val output = ByteArrayOutputStream()
        oriented.compress(Bitmap.CompressFormat.JPEG, 96, output)
        bitmap.recycle()
        if (oriented !== bitmap) oriented.recycle()
        return output.toByteArray()
    }

    private fun cropJpegToAspectRatio(
        bytes: ByteArray,
        aspectRatioMode: AspectRatioMode,
    ): ByteArray {
        val bitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.size) ?: return bytes
        val targetRatio = aspectRatioMode.width.toFloat() / aspectRatioMode.height
        val sourceRatio = bitmap.width.toFloat() / bitmap.height
        val cropWidth: Int
        val cropHeight: Int
        val left: Int
        val top: Int
        if (sourceRatio > targetRatio) {
            cropHeight = bitmap.height
            cropWidth = (cropHeight * targetRatio).toInt()
            left = (bitmap.width - cropWidth) / 2
            top = 0
        } else {
            cropWidth = bitmap.width
            cropHeight = (cropWidth / targetRatio).toInt()
            left = 0
            top = (bitmap.height - cropHeight) / 2
        }
        val cropped = Bitmap.createBitmap(bitmap, left, top, cropWidth, cropHeight)
        val output = ByteArrayOutputStream()
        cropped.compress(Bitmap.CompressFormat.JPEG, 96, output)
        bitmap.recycle()
        if (cropped !== bitmap) cropped.recycle()
        return output.toByteArray()
    }

    private fun writeExifBestEffort(uri: Uri, timestamp: Long) {
        try {
            val file = copyUriToTemp(uri) ?: return
            val exif = ExifInterface(file)
            exif.setAttribute(
                ExifInterface.TAG_DATETIME_ORIGINAL,
                SimpleDateFormat("yyyy:MM:dd HH:mm:ss", Locale.US).apply {
                    timeZone = TimeZone.getDefault()
                }.format(Date(timestamp)),
            )
            exif.setAttribute(ExifInterface.TAG_MAKE, Build.MANUFACTURER)
            exif.setAttribute(ExifInterface.TAG_MODEL, Build.MODEL)
            exif.setAttribute(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL.toString())
            exif.saveAttributes()
            context.contentResolver.openOutputStream(uri, "wt")?.use { output ->
                file.inputStream().use { input -> input.copyTo(output) }
            }
            file.delete()
        } catch (_: Throwable) {
            // EXIF preservation must fail gracefully and never invalidate the saved media entry.
        }
    }

    private fun copyUriToTemp(uri: Uri): File? =
        context.contentResolver.openInputStream(uri)?.use { input ->
            val file = File(context.cacheDir, "chhavi_exif_${System.currentTimeMillis()}.jpg")
            FileOutputStream(file).use { output -> input.copyTo(output) }
            file
        }
}
