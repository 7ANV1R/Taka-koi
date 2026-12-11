package com.takakoi.app.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

class MoneyTest {
    @Test fun parsesWholeTakaWithSeparators() = assertEquals(2533200L, parseTaka("25,332"))
    @Test fun parsesPoisha() = assertEquals(2533272L, parseTaka("25,332.72"))
    @Test fun parsesSubTaka() = assertEquals(91L, parseTaka("0.91"))
    @Test fun parsesTrailingZeros() = assertEquals(105000L, parseTaka("1,050.00"))
    @Test fun parsesPlain() = assertEquals(63900L, parseTaka("639"))
    @Test fun parsesOneDecimal() = assertEquals(650L, parseTaka("6.5"))
    @Test(expected = IllegalArgumentException::class) fun rejectsGarbage() { parseTaka("12a") }
    @Test(expected = IllegalArgumentException::class) fun rejectsThreeDecimals() { parseTaka("1.234") }

    @Test fun formatsPoisha() = assertEquals("৳25,332.72", formatTaka(2533272))
    @Test fun formatsWholeTaka() = assertEquals("৳180", formatTaka(18000))
    @Test fun formatsNegative() = assertEquals("-৳5", formatTaka(-500))
    @Test fun formatsSmall() = assertEquals("৳0.05", formatTaka(5))

    @Test fun smsKeyIsStableHex() {
        val k = smsKey("bKash", 1L, "hi")
        assertEquals(64, k.length)
        assertEquals(k, smsKey("bKash", 1L, "hi"))
        assertNotEquals(k, smsKey("bKash", 1L, "hi!"))
    }
}
