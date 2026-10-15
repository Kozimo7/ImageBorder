package com.example.imageborder

import com.example.imageborder.model.AspectRatioPreset
import com.example.imageborder.model.FrameCalculator
import org.junit.Assert.assertEquals
import org.junit.Test

class FrameCalculatorTest {

    @Test
    fun testVertical2_3ToLandscape3_2() {
        // Vertical (2:3) 3,584 × 5,392 -> 3:2 Landscape -> 8,088 × 5,392, 2,252 px left & right
        val result = FrameCalculator.calculate(3584, 5392, AspectRatioPreset.LANDSCAPE_3_2)
        assertEquals(8088, result.outputWidth)
        assertEquals(5392, result.outputHeight)
        assertEquals(2252, result.paddingLeft)
        assertEquals(2252, result.paddingRight)
        assertEquals(0, result.paddingTop)
        assertEquals(0, result.paddingBottom)
    }

    @Test
    fun testHorizontal3_2ToPortrait3_4() {
        // Horizontal (3:2) 5,397 × 3,590 -> 3:4 Instagram Portrait -> 5,397 × 7,196, 1,803 px top & bottom
        val result = FrameCalculator.calculate(5397, 3590, AspectRatioPreset.PORTRAIT_3_4)
        assertEquals(5397, result.outputWidth)
        assertEquals(7196, result.outputHeight)
        assertEquals(0, result.paddingLeft)
        assertEquals(0, result.paddingRight)
        assertEquals(1803, result.paddingTop)
        assertEquals(1803, result.paddingBottom)
    }

    @Test
    fun testVertical2_3ToPortrait3_4() {
        // Vertical 2:3 3,584 × 5,392 -> 3:4 Instagram Portrait -> 4,044 × 5,392, 230 px left & right
        val result = FrameCalculator.calculate(3584, 5392, AspectRatioPreset.PORTRAIT_3_4)
        assertEquals(4044, result.outputWidth)
        assertEquals(5392, result.outputHeight)
        assertEquals(230, result.paddingLeft)
        assertEquals(230, result.paddingRight)
        assertEquals(0, result.paddingTop)
        assertEquals(0, result.paddingBottom)
    }

    @Test
    fun testGenericDifferentResolutionsPreserveRatio() {
        // Test arbitrary film scan resolution e.g. 6000 x 4000 (3:2 landscape)
        val landscapeResult = FrameCalculator.calculate(6000, 4000, AspectRatioPreset.PORTRAIT_3_4)
        // Target ratio 3:4 = 0.75 -> Target height = 6000 / 0.75 = 8000
        assertEquals(6000, landscapeResult.outputWidth)
        assertEquals(8000, landscapeResult.outputHeight)
        assertEquals(2000, landscapeResult.paddingTop)
        assertEquals(2000, landscapeResult.paddingBottom)
        assertEquals(0, landscapeResult.paddingLeft)
        assertEquals(0, landscapeResult.paddingRight)
    }

    @Test
    fun testCarouselSplitFor3_2Photo() {
        // A 6000 x 4000 (3:2) photo split into 2 slides of 3:4
        val slices = com.example.imageborder.model.CarouselCalculator.calculateSlices(
            inputWidth = 6000,
            inputHeight = 4000,
            preset = com.example.imageborder.model.CarouselPreset.TWO_SLIDES_3_4
        )
        assertEquals(2, slices.size)
        // Slide 1: Left half 0..3000, height 4000 (ratio 3000/4000 = 3/4 = 0.75)
        assertEquals(0, slices[0].cropX)
        assertEquals(0, slices[0].cropY)
        assertEquals(3000, slices[0].cropWidth)
        assertEquals(4000, slices[0].cropHeight)

        // Slide 2: Right half 3000..6000, height 4000 (ratio 3000/4000 = 3/4 = 0.75)
        assertEquals(3000, slices[1].cropX)
        assertEquals(0, slices[1].cropY)
        assertEquals(3000, slices[1].cropWidth)
        assertEquals(4000, slices[1].cropHeight)
    }
}
