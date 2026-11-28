package com.diy.relgraph.util

import org.junit.Assert.assertEquals
import org.junit.Test

class ImageSamplingTest {

    @Test
    fun `小图不采样`() {
        assertEquals(1, ImageSampling.sampleSize(800, 600, 1200))
        assertEquals(1, ImageSampling.sampleSize(256, 256, 256))
    }

    @Test
    fun `12MP 照片按长边采样`() {
        // 4000x3000，目标 1200：采样 2 后 2000x1500，再除 2 会小于目标，所以停在 2
        assertEquals(2, ImageSampling.sampleSize(4000, 3000, 1200))
        // 目标 256：2000>=256, 1000>=256, 500>=256, 250<256 -> sample 8
        assertEquals(8, ImageSampling.sampleSize(4000, 3000, 256))
    }

    @Test
    fun `异常尺寸返回 1`() {
        assertEquals(1, ImageSampling.sampleSize(0, 0, 1200))
        assertEquals(1, ImageSampling.sampleSize(-1, 3000, 1200))
        assertEquals(1, ImageSampling.sampleSize(4000, 3000, 0))
    }
}
