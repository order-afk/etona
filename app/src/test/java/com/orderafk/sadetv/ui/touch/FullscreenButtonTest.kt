package com.orderafk.sadetv.ui.touch

import org.junit.Assert.assertEquals
import org.junit.Test

class FullscreenButtonTest {
    @Test
    fun gap_isWhatACenteredPictureLeavesFree() {
        assertEquals(315, pictureBottomGap(393, 851, fit = true))
        assertEquals(219, pictureBottomGap(360, 640, fit = true))
        assertEquals(40, pictureBottomGap(1280, 800, fit = true))
        assertEquals("reaches the bottom", 0, pictureBottomGap(640, 360, fit = true))
        assertEquals("wider than the picture", 0, pictureBottomGap(851, 393, fit = true))
        assertEquals("fills the window", 0, pictureBottomGap(393, 851, fit = false))
    }
}
