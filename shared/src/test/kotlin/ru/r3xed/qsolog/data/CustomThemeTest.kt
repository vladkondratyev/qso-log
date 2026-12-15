package ru.r3xed.qsolog.data

import kotlin.test.Test
import kotlin.test.assertEquals

class CustomThemeTest {
    @Test
    fun roundTrip() {
        val t = CustomTheme.base(true).with(CustomTheme.Role.ACCENT, 0xFF43A047)
        assertEquals(t, CustomTheme.decode(t.encode()))
        assertEquals(0xFF43A047, CustomTheme.decode(t.encode())[CustomTheme.Role.ACCENT])
        assertEquals(CustomTheme.base(false), CustomTheme.decode(""))
        assertEquals(0xFF0A5C8A, CustomTheme.parseHex("#0a5c8a"))
        assertEquals(null, CustomTheme.parseHex("xyz"))
        assertEquals("#0A5C8A", CustomTheme.hex(0xFF0A5C8A))
        // A pale accent gets dark text, a deep one white.
        assertEquals(0xFF14202B, CustomTheme.base(false).with(CustomTheme.Role.ACCENT, 0xFFFFE0B2)[CustomTheme.Role.ON_ACCENT])
        assertEquals(0xFFFFFFFF, CustomTheme.base(false).with(CustomTheme.Role.ACCENT, 0xFF1A237E)[CustomTheme.Role.ON_ACCENT])
    }

    @Test
    fun meterColours() {
        val r = CustomTheme.Role.METER_LOW
        val t = CustomTheme.base(false).with(r, 0xFF1E88E5)
        assertEquals(0xFF1E88E5, CustomTheme.decode(t.encode())[r])
        assertEquals(CustomTheme.base(false), t.resetMeter())
        // The needle goes with the text until it has a colour of its own.
        val n = CustomTheme.Role.METER_NEEDLE
        val text = CustomTheme.base(false).with(CustomTheme.Role.TEXT, 0xFF880E4F)
        assertEquals(0xFF880E4F, text[n])
        assertEquals(0xFFFF6D00, text.with(n, 0xFFFF6D00).with(CustomTheme.Role.TEXT, 0xFF000000)[n])
        // A theme of 3.6 and older: no meter colours, the needle was the text's.
        val old = text.encode().split(';').filter { !it.startsWith("meter") }.joinToString(";")
        assertEquals(text, CustomTheme.decode(old))
    }
}
