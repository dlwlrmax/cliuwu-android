package com.cliuwu.app.player

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MpvEventParserTest {

    @Test
    fun eofEndFileIsReportedAsEof() {
        assertEquals(EndFileOutcome.Eof, MpvEventParser.endFile("eof", null))
    }

    @Test
    fun errorEndFileUsesFileErrorStringAndSanitizesNewlines() {
        assertEquals(
            EndFileOutcome.Error("Failed to open stream\nsecond line".replace("\n", " ")),
            MpvEventParser.endFile("error", "Failed to open stream\nsecond line"),
        )
        assertEquals(EndFileOutcome.Error(null), MpvEventParser.endFile("error", "   "))
        assertNull((MpvEventParser.endFile("error", "  ") as EndFileOutcome.Error).message)
    }

    @Test
    fun otherReasonsAreIgnored() {
        assertEquals(EndFileOutcome.Other, MpvEventParser.endFile("quit", null))
        assertEquals(EndFileOutcome.Other, MpvEventParser.endFile(null, "x"))
    }
}
