package com.example.imageborder.model

enum class AspectRatioPreset(
    val label: String,
    val subtitle: String,
    val ratioW: Int,
    val ratioH: Int,
    val description: String
) {
    PORTRAIT_3_4(
        label = "3:4 Portrait",
        subtitle = "IG Portrait",
        ratioW = 3,
        ratioH = 4,
        description = "Adds side borders for vertical film (2:3) or top/bottom for landscape (3:2)"
    ),
    LANDSCAPE_3_2(
        label = "3:2 Landscape",
        subtitle = "Wide Frame",
        ratioW = 3,
        ratioH = 2,
        description = "Turns vertical photos into a classic 3:2 landscape canvas with wide side borders"
    ),
    PORTRAIT_4_5(
        label = "4:5 Portrait",
        subtitle = "IG Standard",
        ratioW = 4,
        ratioH = 5,
        description = "Standard vertical feed ratio for Instagram"
    ),
    SQUARE_1_1(
        label = "1:1 Square",
        subtitle = "Classic",
        ratioW = 1,
        ratioH = 1,
        description = "Classic Instagram square format"
    ),
    STORY_9_16(
        label = "9:16 Story",
        subtitle = "Story / Reel",
        ratioW = 9,
        ratioH = 16,
        description = "Full screen story format with top & bottom or side framing"
    );

    val targetRatio: Float get() = ratioW.toFloat() / ratioH.toFloat()
}

data class FrameResult(
    val outputWidth: Int,
    val outputHeight: Int,
    val paddingLeft: Int,
    val paddingRight: Int,
    val paddingTop: Int,
    val paddingBottom: Int,
    val targetPreset: AspectRatioPreset
) {
    val totalHorizontalPadding: Int get() = paddingLeft + paddingRight
    val totalVerticalPadding: Int get() = paddingTop + paddingBottom

    val borderDescription: String
        get() = when {
            totalHorizontalPadding > 0 && totalVerticalPadding > 0 ->
                "+$paddingLeft px L/R, +$paddingTop px T/B"
            totalHorizontalPadding > 0 ->
                "+$paddingLeft px left & right"
            totalVerticalPadding > 0 ->
                "+$paddingTop px top & bottom"
            else -> "No borders added"
        }
}

object FrameCalculator {
    /**
     * Calculates the target canvas size and symmetrical padding so that 100% of the
     * original photo resolution is preserved without downscaling or cropping.
     *
     * @param inputWidth width of the input photo in pixels
     * @param inputHeight height of the input photo in pixels
     * @param preset target aspect ratio
     * @param extraMarginPercent optional extra margin around all 4 sides (0.0 to 0.3)
     */
    fun calculate(
        inputWidth: Int,
        inputHeight: Int,
        preset: AspectRatioPreset,
        extraMarginPercent: Float = 0f
    ): FrameResult {
        require(inputWidth > 0 && inputHeight > 0) { "Dimensions must be positive" }

        val targetRatio = preset.targetRatio
        val inputRatio = inputWidth.toFloat() / inputHeight.toFloat()

        var canvasW: Int
        var canvasH: Int

        // Compare target aspect ratio with input aspect ratio
        // If targetRatio > inputRatio: Target is wider than input -> Canvas height equals input, canvas width expands
        // If targetRatio < inputRatio: Target is taller than input -> Canvas width equals input, canvas height expands
        if (targetRatio > inputRatio) {
            canvasH = inputHeight
            canvasW = Math.round(inputHeight * targetRatio)
        } else {
            canvasW = inputWidth
            canvasH = Math.round(inputWidth / targetRatio)
        }

        // Apply optional uniform margin if requested (inset)
        if (extraMarginPercent > 0f) {
            val marginScale = 1f / (1f - (extraMarginPercent.coerceIn(0f, 0.4f) * 2f))
            canvasW = Math.round(canvasW * marginScale)
            canvasH = Math.round(canvasH * marginScale)
        }

        val totalPadX = (canvasW - inputWidth).coerceAtLeast(0)
        val totalPadY = (canvasH - inputHeight).coerceAtLeast(0)

        val padLeft = totalPadX / 2
        val padRight = totalPadX - padLeft
        val padTop = totalPadY / 2
        val padBottom = totalPadY - padTop

        return FrameResult(
            outputWidth = canvasW,
            outputHeight = canvasH,
            paddingLeft = padLeft,
            paddingRight = padRight,
            paddingTop = padTop,
            paddingBottom = padBottom,
            targetPreset = preset
        )
    }
}
