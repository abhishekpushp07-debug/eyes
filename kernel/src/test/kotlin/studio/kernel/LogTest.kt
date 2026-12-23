package studio.kernel

import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse

class LogTest {
    private val oldSink = Log.sink
    private val oldLevel = Log.minLevel

    @AfterTest
    fun restore() {
        Log.sink = oldSink
        Log.minLevel = oldLevel
    }

    @Test
    fun disabledMessagesAreLazy() {
        var called = false
        Log.minLevel = Level.ERROR
        Log.sink = { _, _, _ -> called = true }
        Log.d("tag") {
            called = true
            "debug"
        }
        Log.w {
            called = true
            LogEvent.LEXICON_MISSING_KEY
        }
        assertFalse(called)
    }

    @Test
    fun debugCarriesTagAndText() {
        val records = mutableListOf<Triple<Level, String, String>>()
        Log.minLevel = Level.DEBUG
        Log.sink = { level, tag, message -> records.add(Triple(level, tag, message)) }
        Log.d("tag") { "text" }
        assertEquals(listOf(Triple(Level.DEBUG, "tag", "text")), records)
    }

    @Test
    fun nonDebugEventsContainOnlyFixedDiagnostics() {
        val records = mutableListOf<Triple<Level, String, String>>()
        Log.minLevel = Level.INFO
        Log.sink = { level, tag, message -> records.add(Triple(level, tag, message)) }
        Log.i { LogEvent.LEXICON_MISSING_KEY }
        Log.w { LogEvent.LEXICON_MISSING_KEY }
        Log.e { LogEvent.LEXICON_MISSING_KEY }
        val expected =
            listOf(Level.INFO, Level.WARN, Level.ERROR).map {
                Triple(it, "Lexicon", "LEXICON_MISSING_KEY")
            }
        assertEquals(expected, records)
    }

    @Test
    fun brokenSinkOrMessageCannotStopPlay() {
        Log.minLevel = Level.DEBUG
        Log.sink = { _, _, _ -> error("broken sink") }
        Log.d("tag") { "debug" }
        Log.d("tag") { error("broken message") }
        Log.e { LogEvent.LEXICON_MISSING_KEY }
        Log.w { error("broken event") }
    }
}
