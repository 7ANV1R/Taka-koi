package com.takakoi.app.data

import org.junit.Assert.assertEquals
import org.junit.Test

class DiffTest {
    private data class R(val id: String, val v: Int)

    @Test fun onlyChangedAddedAndRemoved() {
        val old = listOf(R("a", 1), R("b", 2), R("c", 3))
        val new = listOf(R("a", 1), R("b", 9), R("d", 4))
        val d = diff(old, new) { it.id }
        assertEquals(listOf(R("b", 9), R("d", 4)), d.upserts)
        assertEquals(listOf("c"), d.deletes)
    }

    @Test fun identicalIsEmpty() {
        val d = diff(listOf(R("a", 1)), listOf(R("a", 1))) { it.id }
        assertEquals(0, d.upserts.size + d.deletes.size)
    }
}
