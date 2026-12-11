package com.takakoi.app.core

import org.junit.Assert.assertEquals
import org.junit.Test

class DumpTest {
    @Test fun readsMultilineBodies() {
        val text = "Row: 0 _id=5, address=CITY BANK, date=100, body=line one\nline two\nRow: 1 _id=4, address=bKash, date=90, body=hi, there\n"
        val rows = parseSmsDump(text)
        assertEquals(listOf("CITY BANK", "bKash"), rows.map { it.sender })
        assertEquals("line one\nline two", rows[0].body)
        assertEquals("hi, there", rows[1].body)
        assertEquals(90L, rows[1].date)
        assertEquals(smsKey("bKash", 90, "hi, there"), rows[1].key)
    }
}
