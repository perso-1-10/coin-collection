package io.github.perso110.coins

import org.junit.Assert.*
import org.junit.Test

class LogicTest {
    @Test fun onlyALoneDashIsSkipped() {
        assertTrue(isSkipped(" - "))
        assertFalse(isSkipped("ship-ment"))
        assertFalse(isSkipped("s"))
    }
    @Test fun totalsAreKeptPerCurrency() {
        val result = totals(listOf("250 INR" to 2, "3 USD" to 1, "" to 1))
        assertEquals(500.0, result["INR"]!!, 0.001)
        assertEquals(3.0, result["USD"]!!, 0.001)
    }
    @Test fun csvCellsAreEscaped() {
        assertEquals("\"'=1+1\"", csvCell("=1+1"))
        assertEquals("\"a\"\"b\"", csvCell("a\"b"))
    }
}
