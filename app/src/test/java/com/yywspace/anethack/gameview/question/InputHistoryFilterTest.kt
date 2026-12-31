package com.yywspace.anethack.gameview.question

import org.junit.Assert.assertEquals
import org.junit.Test

class InputHistoryFilterTest {

    private val history = listOf("Elbereth", "The quick brown fox", "lamp")

    @Test
    fun matchesTextInTheMiddleOfHistoryEntry() {
        assertEquals(
            listOf("The quick brown fox"),
            filterInputHistory(history, "quick")
        )
    }

    @Test
    fun matchesCaseInsensitively() {
        assertEquals(
            listOf("The quick brown fox"),
            filterInputHistory(history, "BROWN")
        )
    }

    @Test
    fun preservesHistoryOrder() {
        assertEquals(
            listOf("Elbereth", "The quick brown fox"),
            filterInputHistory(history, "e")
        )
    }

    @Test
    fun trimsQueryAndIgnoresBlankInput() {
        assertEquals(listOf("lamp"), filterInputHistory(history, "  mp "))
        assertEquals(emptyList<String>(), filterInputHistory(history, "  "))
    }
}
