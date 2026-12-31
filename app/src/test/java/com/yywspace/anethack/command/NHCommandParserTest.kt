package com.yywspace.anethack.command

import org.junit.Assert.assertEquals
import org.junit.Test

class NHCommandParserTest {

    @Test
    fun digitOnlyCommandsStillUseCharacterCodes() {
        assertEquals(listOf('\u0001'), keys("1"))
        assertEquals(listOf('\u0004'), keys("4"))
        assertEquals(listOf('\u007f'), keys("127"))
    }

    @Test
    fun literalKeyCommandSendsEveryCharacterAsPressed() {
        assertEquals("1234567890".toList(), keys("K\"1234567890\""))
    }

    @Test
    fun literalKeyCommandDoesNotReadLeadingDigitsAsPrefix() {
        assertEquals("20s".toList(), keys("K\"20s\""))
    }

    @Test
    fun literalKeyCommandCanBeCombinedWithPlainKeys() {
        assertEquals("1qa".toList(), keys("K\"1q\"a"))
    }

    private fun keys(text: String) =
        NHCommandParser.parseNHCommand(text).map { it.key }
}
