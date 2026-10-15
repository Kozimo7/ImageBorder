package com.example.imageborder.util

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.provider.OpenableColumns
import androidx.core.content.FileProvider
import androidx.exifinterface.media.ExifInterface
import com.example.imageborder.model.AspectRatioPreset
import com.example.imageborder.model.FrameCalculator
import com.example.imageborder.model.PhotoItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.io.InputStream
import kotlin.math.max

object ImageUtils {

    suspend fun loadPhotoItem(context: Context, uri: Uri): PhotoItem? = withContext(Dispatchers.IO) {
        try {
            val fileName = getFileName(context, uri) ?: "film_photo.jpg"
            val (width, height, rotation) = getImageDimensionsAndRotation(context, uri)
            if (width <= 0 || height <= 0) return@withContext null

            // The effective dimensions account for EXIF rotation
            val effectiveWidth = if (rotation == 90 || rotation == 270) height else width
            val effectiveHeight = if (rotation == 90 || rotation == 270) width else height

            val previewBitmap = loadPreviewBitmap(context, uri, rotation, maxDimension = 1440)

            PhotoItem(
                uri = uri,
                fileName = fileName,
                originalWidth = effectiveWidth,
                originalHeight = effectiveHeight,
                previewBitmap = previewBitmap
            )
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }

    private fun getFileName(context: Context, uri: Uri): String? {
        var name: String? = null
        if (uri.scheme == "content") {
            val cursor = context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
            cursor?.use {
                if (it.moveToFirst()) {
                    val index = it.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (index >= 0) {
                        name = it.getString(index)
                    }
                }
            }
        }
        if (name == null) {
            name = uri.lastPathSegment
        }
        return name
    }

    private fun getImageDimensionsAndRotation(context: Context, uri: Uri): Triple<Int, Int, Int> {
        var width = 0
        var height = 0
        var rotationDegrees = 0

        // 1. Get raw dimensions without loading pixels
        context.contentResolver.openInputStream(uri)?.use { stream ->
            val options = BitmapFactory.Options().apply {
                inJustDecodeBounds = true
            }
            BitmapFactory.decodeStream(stream, null, options)
            width = options.outWidth
            height = options.outHeight
        }

        // 2. Get EXIF orientation
        try {
            context.contentResolver.openInputStream(uri)?.use { stream ->
                val exif = ExifInterface(stream)
                val orientation = exif.getAttributeInt(
                    ExifInterface.TAG_ORIENTATION,
                    ExifInterface.ORIENTATION_NORMAL
                )
                rotationDegrees = when (orientation) {
                    ExifInterface.ORIENTATION_ROTATE_90 -> 90
                    ExifInterface.ORIENTATION_ROTATE_180 -> 180
                    ExifInterface.ORIENTATION_ROTATE_270 -> 270
                    else -> 0
                }
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }

        return Triple(width, height, rotationDegrees)
    }

    private fun loadPreviewBitmap(
        context: Context,
        uri: Uri,
        rotationDegrees: Int,
        maxDimension: Int = 1440
    ): Bitmap? {
        return context.contentResolver.openInputStream(uri)?.use { stream ->
            // First decode bounds
            val options = BitmapFactory.Options()
            val rawBounds = BitmapFactory.Options().apply {
                inJustDecodeBounds = true
            }
            // Need a fresh stream or mark/reset
            context.contentResolver.openInputStream(uri)?.use { s ->
                BitmapFactory.decodeStream(s, null, rawBounds)
            }

            var inSampleSize = 1
            val maxRaw = max(rawBounds.outWidth, rawBounds.outHeight)
            while (maxRaw / (inSampleSize * 2) >= maxDimension) {
                inSampleSize *= 2
            }

            options.inSampleSize = inSampleSize
            options.inJustDecodeBounds = false

            val decoded = BitmapFactory.decodeStream(stream, null, options) ?: return null

            if (rotationDegrees != 0) {
                val matrix = Matrix().apply { postRotate(rotationDegrees.toFloat()) }
                val rotated = Bitmap.createBitmap(
                    decoded,
                    0,
                    0,
                    decoded.width,
                    decoded.height,
                    matrix,
                    true
                )
                if (rotated != decoded) {
                    decoded.recycle()
                }
                rotated
            } else {
                decoded
            }
        }
    }

    /**
     * Creates the framed high-resolution image and saves it to MediaStore (Gallery).
     */
    suspend fun exportFramedImage(
        context: Context,
        photo: PhotoItem,
        preset: AspectRatioPreset,
        borderColorArgb: Int,
        extraMarginPercent: Float = 0f
    ): Result<Uri> = withContext(Dispatchers.IO) {
        try {
            val frameResult = FrameCalculator.calculate(
                photo.originalWidth,
                photo.originalHeight,
                preset,
                extraMarginPercent
            )

            // Decode source at full resolution
            val fullSourceBitmap = decodeFullResolutionBitmap(context, photo.uri)
                ?: return@withContext Result.failure(Exception("Failed to decode source image at full resolution"))

            // Create target high-res canvas
            val outputBitmap = Bitmap.createBitmap(
                frameResult.outputWidth,
                frameResult.outputHeight,
                Bitmap.Config.ARGB_8888
            )

            val canvas = Canvas(outputBitmap)
            canvas.drawColor(borderColorArgb)

            val paint = Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG)
            canvas.drawBitmap(
                fullSourceBitmap,
                frameResult.paddingLeft.toFloat(),
                frameResult.paddingTop.toFloat(),
                paint
            )

            // Release full source bitmap memory immediately
            fullSourceBitmap.recycle()

            val baseName = photo.fileName.substringBeforeLast(".")
            val outputName = "${baseName}_framed_${preset.ratioW}x${preset.ratioH}_${System.currentTimeMillis()}.jpg"

            val savedUri = saveBitmapToMediaStore(context, outputBitmap, outputName)
            outputBitmap.recycle()

            if (savedUri != null) {
                Result.success(savedUri)
            } else {
                Result.failure(Exception("Failed to save image to gallery"))
            }
        } catch (e: OutOfMemoryError) {
            System.gc()
            Result.failure(Exception("Out of memory during high-resolution export. Try closing background apps."))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Renders framed image to a temporary cache file and returns a shareable FileProvider Uri.
     */
    suspend fun createShareableImage(
        context: Context,
        photo: PhotoItem,
        preset: AspectRatioPreset,
        borderColorArgb: Int,
        extraMarginPercent: Float = 0f
    ): Result<Uri> = withContext(Dispatchers.IO) {
        try {
            val frameResult = FrameCalculator.calculate(
                photo.originalWidth,
                photo.originalHeight,
                preset,
                extraMarginPercent
            )

            val fullSourceBitmap = decodeFullResolutionBitmap(context, photo.uri)
                ?: return@withContext Result.failure(Exception("Failed to decode source image"))

            val outputBitmap = Bitmap.createBitmap(
                frameResult.outputWidth,
                frameResult.outputHeight,
                Bitmap.Config.ARGB_8888
            )

            val canvas = Canvas(outputBitmap)
            canvas.drawColor(borderColorArgb)

            val paint = Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG)
            canvas.drawBitmap(
                fullSourceBitmap,
                frameResult.paddingLeft.toFloat(),
                frameResult.paddingTop.toFloat(),
                paint
            )
            fullSourceBitmap.recycle()

            val cacheFolder = File(context.cacheDir, "images").apply { mkdirs() }
            val shareFile = File(cacheFolder, "share_${System.currentTimeMillis()}.jpg")
            FileOutputStream(shareFile).use { out ->
                outputBitmap.compress(Bitmap.CompressFormat.JPEG, 98, out)
            }
            outputBitmap.recycle()

            val contentUri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                shareFile
            )

            Result.success(contentUri)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun decodeFullResolutionBitmap(context: Context, uri: Uri): Bitmap? {
        val (_, _, rotation) = getImageDimensionsAndRotation(context, uri)

        val decoded = context.contentResolver.openInputStream(uri)?.use { stream ->
            val options = BitmapFactory.Options().apply {
                inSampleSize = 1
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            BitmapFactory.decodeStream(stream, null, options)
        } ?: return null

        return if (rotation != 0) {
            val matrix = Matrix().apply { postRotate(rotation.toFloat()) }
            val rotated = Bitmap.createBitmap(
                decoded,
                0,
                0,
                decoded.width,
                decoded.height,
                matrix,
                true
            )
            if (rotated != decoded) {
                decoded.recycle()
            }
            rotated
        } else {
            decoded
        }
    }

    private fun saveBitmapToMediaStore(context: Context, bitmap: Bitmap, fileName: String): Uri? {
        val contentValues = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
            put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/FilmFrames")
                put(MediaStore.Images.Media.IS_PENDING, 1)
            }
        }

        val resolver = context.contentResolver
        val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, contentValues) ?: return null

        return try {
            resolver.openOutputStream(uri)?.use { stream ->
                if (!bitmap.compress(Bitmap.CompressFormat.JPEG, 98, stream)) {
                    throw Exception("Failed to compress bitmap")
                }
            }

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                contentValues.clear()
                contentValues.put(MediaStore.Images.Media.IS_PENDING, 0)
                resolver.update(uri, contentValues, null, null)
            }
            uri
        } catch (e: Exception) {
            e.printStackTrace()
            resolver.delete(uri, null, null)
            null
        }
    }

    fun shareImage(context: Context, uri: Uri) {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "image/jpeg"
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(intent, "Share Framed Photo")
        chooser.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(chooser)
    }

    fun shareMultipleImages(context: Context, uris: ArrayList<Uri>) {
        val intent = Intent(Intent.ACTION_SEND_MULTIPLE).apply {
            type = "image/jpeg"
            putParcelableArrayListExtra(Intent.EXTRA_STREAM, uris)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(intent, "Share Carousel to Instagram")
        chooser.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(chooser)
    }

    /**
     * Slices photo into seamless carousel slides and saves them to MediaStore.
     */
    suspend fun exportCarouselSlides(
        context: Context,
        photo: PhotoItem,
        preset: com.example.imageborder.model.CarouselPreset,
        cropMode: com.example.imageborder.model.CarouselCropMode = com.example.imageborder.model.CarouselCropMode.FILL
    ): Result<List<Uri>> = withContext(Dispatchers.IO) {
        try {
            val slices = com.example.imageborder.model.CarouselCalculator.calculateSlices(
                inputWidth = photo.originalWidth,
                inputHeight = photo.originalHeight,
                preset = preset,
                cropMode = cropMode
            )

            val fullSourceBitmap = decodeFullResolutionBitmap(context, photo.uri)
                ?: return@withContext Result.failure(Exception("Failed to decode source image"))

            val savedUris = mutableListOf<Uri>()
            val baseName = photo.fileName.substringBeforeLast(".")

            slices.forEachIndexed { i, slice ->
                val sliceBitmap = Bitmap.createBitmap(
                    fullSourceBitmap,
                    slice.cropX,
                    slice.cropY,
                    slice.cropWidth,
                    slice.cropHeight
                )
                val fileName = "${baseName}_slide_${i + 1}_of_${preset.slideCount}.jpg"
                val uri = saveBitmapToMediaStore(context, sliceBitmap, fileName)
                sliceBitmap.recycle()
                if (uri != null) {
                    savedUris.add(uri)
                }
            }

            fullSourceBitmap.recycle()

            if (savedUris.size == preset.slideCount) {
                Result.success(savedUris)
            } else {
                Result.failure(Exception("Saved ${savedUris.size} of ${preset.slideCount} slides"))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Slices photo into temporary cache files and returns shareable Uris for Instagram carousel.
     */
    suspend fun createShareableCarousel(
        context: Context,
        photo: PhotoItem,
        preset: com.example.imageborder.model.CarouselPreset,
        cropMode: com.example.imageborder.model.CarouselCropMode = com.example.imageborder.model.CarouselCropMode.FILL
    ): Result<ArrayList<Uri>> = withContext(Dispatchers.IO) {
        try {
            val slices = com.example.imageborder.model.CarouselCalculator.calculateSlices(
                inputWidth = photo.originalWidth,
                inputHeight = photo.originalHeight,
                preset = preset,
                cropMode = cropMode
            )

            val fullSourceBitmap = decodeFullResolutionBitmap(context, photo.uri)
                ?: return@withContext Result.failure(Exception("Failed to decode source image"))

            val cacheFolder = File(context.cacheDir, "images").apply { mkdirs() }
            val uris = ArrayList<Uri>()

            slices.forEachIndexed { i, slice ->
                val sliceBitmap = Bitmap.createBitmap(
                    fullSourceBitmap,
                    slice.cropX,
                    slice.cropY,
                    slice.cropWidth,
                    slice.cropHeight
                )
                val shareFile = File(cacheFolder, "carousel_slide_${i + 1}_${System.currentTimeMillis()}.jpg")
                FileOutputStream(shareFile).use { out ->
                    sliceBitmap.compress(Bitmap.CompressFormat.JPEG, 98, out)
                }
                sliceBitmap.recycle()

                val contentUri = FileProvider.getUriForFile(
                    context,
                    "${context.packageName}.fileprovider",
                    shareFile
                )
                uris.add(contentUri)
            }

            fullSourceBitmap.recycle()
            Result.success(uris)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
