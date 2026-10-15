package com.example.imageborder.model

enum class CarouselPreset(
    val label: String,
    val subtitle: String,
    val slideCount: Int,
    val slideRatioW: Int,
    val slideRatioH: Int,
    val description: String
) {
    TWO_SLIDES_3_4(
        label = "2 Slides (3:4)",
        subtitle = "Zero Crop for 3:2 Film",
        slideCount = 2,
        slideRatioW = 3,
        slideRatioH = 4,
        description = "Splits a 3:2 film frame into two seamless 3:4 Instagram portrait slides with zero borders and zero cropping!"
    ),
    TWO_SLIDES_4_5(
        label = "2 Slides (4:5)",
        subtitle = "Standard IG 4:5",
        slideCount = 2,
        slideRatioW = 4,
        slideRatioH = 5,
        description = "Two standard 4:5 portrait slides for classic Instagram feeds."
    );

    val slideRatio: Float get() = slideRatioW.toFloat() / slideRatioH.toFloat()
    val totalRatio: Float get() = slideCount * slideRatio
}

enum class CarouselCropMode(val title: String) {
    FILL("Full Bleed (Crop to fit)"),
    FIT("Keep Whole Photo (Add Border)")
}

data class SlideSlice(
    val index: Int,
    val totalSlides: Int,
    val cropX: Int,
    val cropY: Int,
    val cropWidth: Int,
    val cropHeight: Int
)

object CarouselCalculator {

    /**
     * Calculates the exact slice boundaries for each slide in a seamless carousel.
     * When input is 3:2 and preset is TWO_SLIDES_3_4, there is mathematically 0% crop.
     */
    fun calculateSlices(
        inputWidth: Int,
        inputHeight: Int,
        preset: CarouselPreset,
        cropMode: CarouselCropMode = CarouselCropMode.FILL
    ): List<SlideSlice> {
        val totalTargetRatio = preset.totalRatio
        val inputRatio = inputWidth.toFloat() / inputHeight.toFloat()

        var canvasW: Int
        var canvasH: Int
        var startX = 0
        var startY = 0

        if (cropMode == CarouselCropMode.FILL) {
            // Crop source to match total target ratio
            if (inputRatio > totalTargetRatio) {
                // Source is wider than needed -> crop left & right
                canvasH = inputHeight
                canvasW = Math.round(inputHeight * totalTargetRatio)
                startX = (inputWidth - canvasW) / 2
                startY = 0
            } else {
                // Source is taller than needed -> crop top & bottom
                canvasW = inputWidth
                canvasH = Math.round(inputWidth / totalTargetRatio)
                startX = 0
                startY = (inputHeight - canvasH) / 2
            }
        } else {
            // Fit mode: source fully contained inside total canvas
            canvasW = inputWidth
            canvasH = inputHeight
            startX = 0
            startY = 0
        }

        val slideWidth = canvasW / preset.slideCount
        val slices = mutableListOf<SlideSlice>()

        for (i in 0 until preset.slideCount) {
            val sliceX = startX + (i * slideWidth)
            val currentSliceWidth = if (i == preset.slideCount - 1) {
                (startX + canvasW) - sliceX
            } else {
                slideWidth
            }

            slices.add(
                SlideSlice(
                    index = i,
                    totalSlides = preset.slideCount,
                    cropX = sliceX,
                    cropY = startY,
                    cropWidth = currentSliceWidth,
                    cropHeight = canvasH
                )
            )
        }

        return slices
    }
}
