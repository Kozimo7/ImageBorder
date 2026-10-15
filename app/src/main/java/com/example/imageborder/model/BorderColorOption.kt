package com.example.imageborder.model

import androidx.compose.ui.graphics.Color

enum class BorderColorOption(
    val title: String,
    val color: Color,
    val argbInt: Int
) {
    WHITE("Pure White", Color(0xFFFFFFFF), android.graphics.Color.WHITE),
    BLACK("Pure Black", Color(0xFF000000), android.graphics.Color.BLACK),
    CREAM("Warm Cream", Color(0xFFF7F5EE), android.graphics.Color.rgb(247, 245, 238)),
    GRAY("Soft Gray", Color(0xFFE5E5EA), android.graphics.Color.rgb(229, 229, 234));

    companion object {
        val DEFAULT = WHITE
    }
}
