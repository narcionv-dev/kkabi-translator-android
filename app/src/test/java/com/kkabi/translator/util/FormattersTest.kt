package com.kkabi.translator.util

import org.junit.Assert.assertTrue
import org.junit.Test

class FormattersTest {

    @Test
    fun `formats epoch millis as yyyy-MM-dd HH mm`() {
        val formatted = formatTimestamp(1_766_000_000_000L)
        assertTrue(formatted, Regex("""\d{4}-\d{2}-\d{2} \d{2}:\d{2}""").matches(formatted))
    }
}
