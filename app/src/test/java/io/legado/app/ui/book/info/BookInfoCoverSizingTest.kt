package io.legado.app.ui.book.info

import org.junit.Assert.assertEquals
import org.junit.Test

class BookInfoCoverSizingTest {

    @Test
    fun standardPortraitRatioPreservesExistingDetailHeight() {
        assertEquals(156.8f, bookInfoCoverHeightDp(5f / 7f), 0.01f)
    }

    @Test
    fun wideCoversUseWidthScaledMinimumHeight() {
        assertEquals(80f * 112f / 72f, bookInfoCoverHeightDp(1f), 0.01f)
    }

    @Test
    fun tallCoversUseWidthScaledMaximumHeight() {
        assertEquals(140f * 112f / 72f, bookInfoCoverHeightDp(0.4f), 0.01f)
    }

    @Test
    fun invalidRatiosUseTheStandardPortraitRatio() {
        assertEquals(156.8f, bookInfoCoverHeightDp(Float.NaN), 0.01f)
    }

    @Test
    fun detailCoverFitsInside270By150WithoutCropping() {
        val (portraitWidth, portraitHeight) = bookInfoCoverDisplaySizeDp(5f / 7f)
        assertEquals(150f * 5f / 7f, portraitWidth, 0.01f)
        assertEquals(150f, portraitHeight, 0.01f)

        val (wideWidth, wideHeight) = bookInfoCoverDisplaySizeDp(16f / 9f)
        assertEquals(150f * 16f / 9f, wideWidth, 0.01f)
        assertEquals(150f, wideHeight, 0.01f)

        val (flatterWidth, flatterHeight) = bookInfoCoverDisplaySizeDp(2f)
        assertEquals(270f, flatterWidth, 0.01f)
        assertEquals(135f, flatterHeight, 0.01f)
    }
}
