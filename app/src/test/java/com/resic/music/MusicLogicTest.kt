package com.resic.music

import com.resic.music.utils.TimeFormatter
import org.junit.Assert.assertEquals
import org.junit.Test

class MusicLogicTest {
    @Test
    fun formatMsFormatsMinutesAndHours() {
        assertEquals("0:00", TimeFormatter.formatMs(0L))
        assertEquals("3:34", TimeFormatter.formatMs(214_000L))
        assertEquals("1:01:01", TimeFormatter.formatMs(3_661_000L))
    }
}
