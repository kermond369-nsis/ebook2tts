package com.kermond.ebook2tts.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RuntimeLogBufferTest {

    @Test
    fun append_sanitizesSecretsAndBoundsCapacity() {
        val buf = RuntimeLogBuffer(maxLines = 3)
        val line1 = buf.append(
            level = "W",
            tag = "OnlineBackend",
            message = "HTTP 401 Bearer abc.def.ghi sk-secret123456\nnext line",
            timestampMs = 1_700_000_000_000L,
        )
        assertTrue(line1.contains("[W/OnlineBackend]"))
        assertTrue(line1.contains("Bearer ***"))
        assertFalse(line1.contains("abc.def.ghi"))
        assertFalse(line1.contains("sk-secret123456"))
        assertFalse(line1.contains("\n"))

        buf.append("I", "Synth", "msg 2", 1_700_000_001_000L)
        buf.append("I", "Synth", "msg 3", 1_700_000_002_000L)
        buf.append("I", "Synth", "msg 4", 1_700_000_003_000L)

        val snap = buf.snapshot()
        assertEquals(3, snap.size)
        assertTrue(snap[0].contains("msg 2"))
        assertTrue(snap[2].contains("msg 4"))
    }

    @Test
    fun loadPersistedLines_andClear_work() {
        val buf = RuntimeLogBuffer(maxLines = 2)
        buf.loadPersistedLines(
            listOf(
                "01-01 10:00:00.000 [I/Init] first tp-secret999",
                "01-01 10:00:01.000 [I/Init] second",
                "01-01 10:00:02.000 [I/Init] third",
            ),
        )
        val loaded = buf.snapshot()
        assertEquals(2, loaded.size)
        assertTrue(loaded[0].contains("second"))
        assertTrue(loaded[1].contains("third"))

        buf.clear()
        assertTrue(buf.snapshot().isEmpty())
    }
}
