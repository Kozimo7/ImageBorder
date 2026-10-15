package com.example.imageborder.model

import android.graphics.Bitmap
import android.net.Uri
import java.util.UUID

data class PhotoItem(
    val id: String = UUID.randomUUID().toString(),
    val uri: Uri,
    val fileName: String,
    val originalWidth: Int,
    val originalHeight: Int,
    val previewBitmap: Bitmap?,
    val isPortrait: Boolean = originalHeight > originalWidth
) {
    val aspectRatioString: String
        get() {
            val r = originalWidth.toFloat() / originalHeight.toFloat()
            return when {
                Math.abs(r - (2f / 3f)) < 0.05f -> "2:3 Portrait"
                Math.abs(r - (3f / 2f)) < 0.05f -> "3:2 Landscape"
                Math.abs(r - (3f / 4f)) < 0.05f -> "3:4 Portrait"
                Math.abs(r - (4f / 5f)) < 0.05f -> "4:5 Portrait"
                Math.abs(r - 1.0f) < 0.05f -> "1:1 Square"
                else -> if (isPortrait) "Portrait (${String.format("%.2f", r)})" else "Landscape (${String.format("%.2f", r)})"
            }
        }

    val dimensionString: String
        get() = "%,d × %,d px".format(originalWidth, originalHeight)
}
