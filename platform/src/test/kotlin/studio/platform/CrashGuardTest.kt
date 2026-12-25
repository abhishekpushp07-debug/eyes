package studio.platform

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import studio.kernel.Level
import studio.kernel.Log
import studio.kernel.LogEvent
import studio.kernel.TitleId
import studio.testkit.FakeWallClock
import java.io.File
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

internal class CrashGuardTest {
    @get:Rule
    val files = TemporaryFolder()
    private val clock = FakeWallClock()
    private val title = TitleId("fixture")

    @Test
    fun recordsOnlyDiagnosticIdentifiersBeforeCallingThePreviousHandler() {
        val output = files.root.resolve("crash/last.json")
        val error = sampleError()
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        val level = Log.minLevel
        try {
            var delegated: Throwable? = null
            Thread.setDefaultUncaughtExceptionHandler { _, caught ->
                assertTrue(output.isFile)
                delegated = caught
            }
            Log.minLevel = Level.DEBUG
            var writer: Thread? = null
            val directory = {
                writer = Thread.currentThread()
                files.root
            }
            CrashGuard(directory, clock, VERSION).use { active ->
                active.install()
                active.enter(title, EPISODE)
                repeat(SAMPLES) { Log.i { LogEvent.LEXICON_MISSING_KEY } }
                Log.d("private") { PRIVATE_STORY_MARKER }
                Log.sink(Level.WARN, "private", PRIVATE_STORY_MARKER)
                val thread = Thread { throw error }
                thread.start()
                thread.join()
                assertSame(error, delegated)
                assertFalse(assertNotNull(writer) === thread)
                verify(output, assertNotNull(active.previous()))
            }
        } finally {
            Thread.setDefaultUncaughtExceptionHandler(previous)
            Log.minLevel = level
        }
    }

    @Test
    fun repeatedEarlyFailuresEnableSafeModeUntilNormalExit() {
        val first = guard()
        clock.advanceBy(QUICK)
        first.uncaughtException(Thread.currentThread(), IllegalStateException())
        assertFalse(assertNotNull(guard().previous()).safeMode)
        val second = guard()
        clock.advanceBy(QUICK)
        second.uncaughtException(Thread.currentThread(), IllegalStateException())
        assertTrue(assertNotNull(guard().previous()).safeMode)
        guard().normalExit()
        assertNull(guard().previous())
        val late = guard()
        clock.advanceBy(LATE)
        late.uncaughtException(Thread.currentThread(), IllegalStateException())
        guard().uncaughtException(Thread.currentThread(), IllegalStateException())
        assertFalse(assertNotNull(guard().previous()).safeMode)
    }

    @Test
    fun readingOnceRetainsOnlyTheCounterUntilAStableLaunch() {
        val first = guard()
        first.enter(title, EPISODE)
        first.uncaughtException(Thread.currentThread(), IllegalStateException())
        val next = guard()
        assertEquals(title, assertNotNull(next.takePrevious()).title)
        val retained = files.root.resolve("crash/last.json")
        assertEquals(setOf("time", "version", "streak"), Json.parseToJsonElement(retained.readText()).jsonObject.keys)
        assertNull(guard().takePrevious())
        next.clearStableLaunch()
        next.uncaughtException(Thread.currentThread(), IllegalStateException())
        clock.advanceBy(LATE)
        next.clearStableLaunch()
        val third = guard()
        assertTrue(assertNotNull(third.takePrevious()).safeMode)
        clock.advanceBy(LATE)
        third.clearStableLaunch()
        assertFalse(retained.exists())
        assertNull(guard().takePrevious())
    }

    @Test
    fun restartingLaterStillCountsTwoCrashesDuringTheFirstMinuteOfEachLaunch() {
        val first = guard()
        clock.advanceBy(EARLY)
        first.uncaughtException(Thread.currentThread(), IllegalStateException())
        clock.advanceBy(LATE)
        val second = guard()
        assertFalse(assertNotNull(second.takePrevious()).safeMode)
        clock.advanceBy(EARLY)
        second.uncaughtException(Thread.currentThread(), IllegalStateException())
        assertTrue(assertNotNull(guard().takePrevious()).safeMode)
    }

    @Test
    fun brokenRecordCannotPreventLaunch() {
        val folder = files.newFolder("crash")
        folder.resolve("last.json").writeText("{")
        assertNull(guard().previous())
    }

    private fun sampleError(): IllegalStateException {
        val error = IllegalStateException(PRIVATE_STORY_MARKER)
        error.stackTrace =
            Array(SAMPLES) { index ->
                val owner =
                    when (index) {
                        ZERO -> "android.os.Looper"
                        FIRST -> "a.b"
                        else -> "studio.app.Root"
                    }
                StackTraceElement(owner, "method", PRIVATE_STORY_MARKER, index)
            }
        return error
    }

    private fun guard(): CrashGuard = CrashGuard({ files.root }, clock, VERSION)

    private fun verify(
        file: File,
        record: CrashReport,
    ) {
        assertEquals(title, record.title)
        assertEquals(EPISODE, record.episode)
        val text = file.readText()
        assertEquals(record.debugText, text)
        assertFalse(PRIVATE_STORY_MARKER in text)
        assertFalse("android.os.Looper" in text)
        assertTrue("a.b.method:1" in text)
        val values = Json.parseToJsonElement(text).jsonObject
        assertEquals(clock.epochMs().toString(), values.getValue("time").jsonPrimitive.content)
        assertEquals(VERSION, values.getValue("version").jsonPrimitive.content)
        assertEquals(IllegalStateException::class.java.name, values.getValue("exception").jsonPrimitive.content)
        assertEquals(FRAMES, values.getValue("frames").jsonArray.size)
        assertEquals(LOGS, values.getValue("logs").jsonArray.size)
    }

    private companion object {
        const val VERSION = "0.1"
        const val EPISODE = 3
        const val PRIVATE_STORY_MARKER = "sensitive test string"
        const val SAMPLES = 27
        const val ZERO = 0
        const val FIRST = 1
        const val EARLY = 40_000L
        const val LOGS = 20
        const val FRAMES = 10
        const val QUICK = 3_000L
        const val LATE = 60_001L
    }
}
