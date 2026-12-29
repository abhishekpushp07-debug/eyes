package studio.ui.phone

import java.io.File
import org.junit.Assert.*
import org.junit.Test
import studio.ui.phone.dev.Inspector
import studio.ui.phone.dev.Inspector.Item
import studio.ui.phone.dev.Inspector.Message
import studio.ui.phone.dev.Inspector.Option
import studio.ui.phone.dev.Inspector.Outline
import studio.ui.phone.dev.Inspector.Picture
import studio.ui.phone.dev.Inspector.Question
import studio.ui.phone.dev.Inspector.Shape
import studio.ui.phone.dev.Inspector.Staged

class InspectorTest {
    private data class Pin(val revision: Int)
    private val initial = Pin(1)
    private var selected: Pin? = initial
    private val short = """message(t, "A")"""
    private val exact = """message(t, 00:01, "A1")"""
    private val matches = mapOf(short to listOf("m1", "m2"), exact to listOf("m1"))
    private val message = Item(4, listOf(short, exact), Message("cast-1", "pace-2"))
    private val rows = mutableMapOf("m1" to message)
    private val copied = mutableListOf<String>()
    private var intents = 0
    private var reads = 0
    private var retireAt = ""
    private fun read(pin: Pin, step: String) {
        assertSame(selected, pin)
        reads++
        if (step == retireAt) selected = pin.copy()
    }

    private val inspector = Inspector(
        { selected },
        { pin, target ->
            read(pin, "item")
            rows[target]
        },
        { pin, at ->
            read(pin, "map")
            mapOf(4 to 37, 5 to 51)[at]
        },
        { pin, anchor ->
            read(pin, "binder")
            matches[anchor].orEmpty()
        },
        { copied += it },
    )

    @Test fun messagePanelCopiesOnlyAnAnchorResolvingToThatOccurrence() {
        val surface = checkNotNull(inspector.bind(true))
        val panel = checkNotNull(surface.tap("m1") { intents++ })
        assertEquals(37, panel.line)
        assertEquals(Message("cast-1", "pace-2"), panel.details)
        assertTrue(surface.copy(panel))
        assertEquals(exact, copied.single())
        assertEquals(listOf("m1"), matches[copied.single()])
        assertEquals(0, intents)
    }

    @Test fun pointingQuestionRetainsEveryOptionTargetResultAndDestinationInOrder() {
        val options = listOf(
            Option("o1", listOf("region(a,r1)", "region(a,r2)"), "x", "step2"),
            Option("o2", listOf("region(a,r3)"), "y", "step3"),
        )
        rows["q"] = Item(5, listOf("q"), Question("s1", "point", options))
        val surface = checkNotNull(inspector.bind(true))
        val panel = checkNotNull(surface.tap("q") { intents++ })
        assertEquals(51, panel.line)
        val question = panel.details as Question
        assertEquals("s1", question.skill)
        assertEquals("point", question.form)
        assertEquals(options, question.options)
        assertFalse(surface.copy(panel))
        assertEquals(0, intents)
    }

    @Test fun artAndStagePanelsExposeOutlinesAndKeysWithoutInventingAMissingLine() {
        val outline = Outline("r", Shape.CIRCLE, listOf(0.2f, 0.4f, 0.1f))
        val art = Picture("a", "art-2", listOf(outline))
        val stage = Staged("stage-3", mapOf("typing" to "none", "hold" to "1"))
        val surface = checkNotNull(inspector.bind(true))
        for (detail in listOf(art, stage)) {
            rows["x"] = Item(7, listOf(exact), detail)
            val panel = checkNotNull(surface.tap("x") { intents++ })
            assertNull(panel.line)
            assertEquals(detail, panel.details)
            assertFalse(surface.copy(panel))
        }
        assertTrue(copied.isEmpty())
        assertEquals(0, intents)
    }

    @Test fun disabledForwardsOnceEnabledConsumesMissesAndModeChangesRetireOldHandlers() {
        val off = checkNotNull(inspector.bind(false))
        assertNull(off.tap("m1") { intents++ })
        assertEquals(1, intents)
        assertEquals(0, reads)
        val on = checkNotNull(inspector.bind(true))
        assertNull(off.tap("m1") { intents++ })
        val panel = checkNotNull(on.tap("m1") { intents++ })
        assertNull(on.tap("missing") { intents++ })
        assertFalse(on.copy(panel))
        val newer = checkNotNull(on.tap("m1") { intents++ })
        inspector.bind(false)
        assertFalse(on.copy(newer))
        assertNull(on.tap("m1") { intents++ })
        assertEquals(1, intents)
        assertTrue(copied.isEmpty())
    }

    @Test fun equalReplacementOrLossBeforeATapBlocksReadsStoryAndClipboard() {
        for (enabled in listOf(true, false)) {
            selected = initial
            val surface = checkNotNull(inspector.bind(enabled))
            selected = initial.copy()
            assertNull(surface.tap("m1") { intents++ })
            selected = null
            assertNull(surface.tap("m1") { intents++ })
            assertNull(inspector.bind(enabled))
        }
        assertEquals(0, reads)
        assertEquals(0, intents)
        assertTrue(copied.isEmpty())
    }

    @Test fun replacementWhileReadingMetadataMapOrBinderNeverLeaksStaleResults() {
        for (step in listOf("item", "map", "binder")) {
            selected = initial
            retireAt = step
            val surface = checkNotNull(inspector.bind(true))
            val panel = surface.tap("m1") { intents++ }
            if (step == "binder") assertFalse(surface.copy(checkNotNull(panel))) else assertNull(panel)
        }
        assertTrue(copied.isEmpty())
        assertEquals(0, intents)
    }

    @Test fun retirementAfterResolvingTheUniqueHitStillSuppressesCopy() {
        rows["m1"] = Item(4, listOf(exact), message.details)
        val surface = checkNotNull(inspector.bind(true))
        val panel = checkNotNull(surface.tap("m1") { intents++ })
        retireAt = "binder"
        assertFalse(surface.copy(panel))
        assertTrue(copied.isEmpty())
        assertEquals(0, intents)
    }

    @Test fun inspectorSourceStaysInsideDebug() {
        val src = File(System.getProperty("phone.src", "src"))
        val declaration = Regex("""\bclass\s+Inspector\b""")
        val files = src.walkTopDown().filter { it.extension in listOf("kt", "java") }
        val owners = files.filter { declaration.containsMatchIn(it.readText()) }
        assertEquals(
            listOf("debug/kotlin/studio/ui/phone/dev/Inspector.kt"),
            owners.map { it.relativeTo(src).path }.toList(),
        )
    }
}
