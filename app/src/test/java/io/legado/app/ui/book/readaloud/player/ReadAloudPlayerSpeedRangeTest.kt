package io.legado.app.ui.book.readaloud.player

import io.legado.app.domain.model.readaloud.ReadAloudSpeedLimit
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * 语速调节范围相关纯逻辑测试。
 *
 * 语速刻度统一为 0..160，实际倍率 = (speed + 10) / 20，覆盖 0.5X..8.5X（0.05X 精度）。
 */
class ReadAloudPlayerSpeedRangeTest {

    @Test
    fun `speed range matches classic read aloud control`() {
        assertEquals(0, READ_ALOUD_SPEED_MIN)
        assertEquals(160, READ_ALOUD_SPEED_MAX)
    }

    @Test
    fun `slider steps cover every integer in the range`() {
        // 0..160 共 161 个刻度点，steps = 刻度点 - 2 = 159
        assertEquals(159, READ_ALOUD_SPEED_MAX - READ_ALOUD_SPEED_MIN - 1)
    }

    @Test
    fun `coerce clamps below minimum`() {
        assertEquals(READ_ALOUD_SPEED_MIN, coerceReadAloudSpeed(-5))
        assertEquals(READ_ALOUD_SPEED_MIN, coerceReadAloudSpeed(Int.MIN_VALUE))
    }

    @Test
    fun `coerce clamps above maximum`() {
        assertEquals(READ_ALOUD_SPEED_MAX, coerceReadAloudSpeed(999))
        assertEquals(READ_ALOUD_SPEED_MAX, coerceReadAloudSpeed(Int.MAX_VALUE))
    }

    @Test
    fun `coerce keeps in-range values unchanged`() {
        assertEquals(0, coerceReadAloudSpeed(0))
        assertEquals(10, coerceReadAloudSpeed(10))
        assertEquals(80, coerceReadAloudSpeed(80))
        assertEquals(160, coerceReadAloudSpeed(160))
    }

    @Test
    fun `normal speed uses tick 10 on the new scale`() {
        assertEquals("1.0", formatReadAloudSpeedLabel(10))
        assertEquals("2.0", formatReadAloudSpeedLabel(30))
        assertEquals("8.0", formatReadAloudSpeedLabel(150))
        assertEquals("8.5", formatReadAloudSpeedLabel(160))
    }

    @Test
    fun `format label keeps fractional display`() {
        assertEquals("0.5", formatReadAloudSpeedLabel(READ_ALOUD_SPEED_MIN))
        assertEquals("1.5", formatReadAloudSpeedLabel(20))
        assertEquals("2.5", formatReadAloudSpeedLabel(40))
        assertEquals("1.2", formatReadAloudSpeedLabel(14))
        assertEquals("8.5", formatReadAloudSpeedLabel(READ_ALOUD_SPEED_MAX))
    }

    @Test
    fun `player slider value beyond old 20 cap is now supported`() {
        // 回归：旧播放器上限 20，修复后 0..160 内任意值都应可用
        assertEquals(40, coerceReadAloudSpeed(40))
        assertEquals("2.5", formatReadAloudSpeedLabel(40))
        assertEquals(80, coerceReadAloudSpeed(80))
        assertEquals("4.5", formatReadAloudSpeedLabel(80))
    }

    @Test
    fun `slider max follows the active playback pipeline cap`() {
        // ExoPlayer 默认音频链路（DefaultAudioSink）封顶 8.0×，对应滑杆 150
        assertEquals(150, ReadAloudSpeedLimit.sliderMax(8f))
        // 系统 TTS 直读沿用 8.5×，对应滑杆 160
        assertEquals(160, ReadAloudSpeedLimit.sliderMax(8.5f))
    }
}