package com.kermond.ebook2tts.engine

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RuntimeLogSanitizeTest {

    @Test
    fun runtimeLog_recordsSanitizedEventsAndClearsWithoutAndroidContext() {
        RuntimeLog.clear()
        RuntimeLog.i("UnitTest", "hello Bearer secretToken123 sk-mykey999")
        val entries = RuntimeLog.recent()
        assertTrue(entries.isNotEmpty())
        val last = entries.last()
        assertTrue(last.contains("Bearer ***"))
        assertFalse(last.contains("secretToken123"))
        assertFalse(last.contains("sk-mykey999"))

        RuntimeLog.clear()
        assertTrue(RuntimeLog.recent().isEmpty())
    }
}
