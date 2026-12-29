@file:Suppress("MagicNumber") // Numbers of lines, counted by hand.

package studio.surfaces

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.BroadcastFrameClock
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Composer
import androidx.compose.runtime.CompositionTracer
import androidx.compose.runtime.InternalComposeTracingApi
import androidx.compose.runtime.MonotonicFrameClock
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.unit.dp
import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toPersistentList
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.surfaces.statement.PageLine
import studio.surfaces.statement.StatementSheet
import studio.surfaces.statement.statementPage
import studio.ui.kit.StudioTheme
import studio.ui.testkit.Shot
import studio.ui.testkit.ShotConfig
import studio.ui.testkit.matrix
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class StatementPageTest {
    @Test
    fun theEmptyPage() = everyWay("statement-empty") { laid(blank) }

    @Test
    fun halfWrittenWithALineTakenBack() = everyWay("statement-struck") { laid(struckPage) }

    @Test
    fun everyLineWritten() = everyWay("statement-full") { laid(full) }

    @Test
    fun hindi() {
        Shot.matrix(
            "statement-hindi",
            scales = listOf(NORMAL, ShotConfig.ACCESSIBLE_FONT),
            devices = listOf(ShotConfig.PhoneSmall),
        ) { hearingDesk(HearingWords.HINDI) { laid(hindiPage) } }
    }

    @Test
    fun writingALineTouchesNoOtherLine() {
        val page = OpenPage(struckPage)
        page.play {
            nodes()
            val ran =
                page.traced {
                    page.sheet = struckPage.write(LAST, PageLine("I put it back before eight."))
                    advance(FRAME)
                }
            assertEquals(1, ran.count { it.startsWith(PLACE) }, "$ran")
            assertEquals(1, ran.count { it.startsWith(INK) }, "$ran")
            val running = page.traced { advance(WRITING) }
            assertEquals(emptyList(), running, "only the pen moves, and it is drawn")
        }
    }

    /** The rule under the pen draws breath twice. A page he only reads must not keep the phone awake. */
    @Test
    fun aPageThatWaitsAsksForNoFrames() {
        val page = OpenPage(struckPage)
        page.play {
            nodes()
            page.sheet = page.sheet.copy(open = 4)
            advance(FRAME)
            assertTrue(page.asksForFrames)
            advance(BREATHS)
            assertFalse(page.asksForFrames)
        }
    }

    @Test
    fun whatHeStruckIsReadOutAfterWhatStands() {
        OpenPage(struckPage).play {
            val read = nodes().map { it.description }
            val line = "Line 2. I opened the box. Struck out: I never opened it."
            assertEquals(listOf(line), read.filter { it.startsWith("Line 2.") })
            assertEquals(listOf("Line 4. Empty."), read.filter { it.startsWith("Line 4.") })
        }
    }

    @Test
    fun aTouchOpensTheLineItMeans() {
        val page = OpenPage(struckPage)
        page.play {
            assertEquals(listOf("Line 4. Empty."), open())
            nodes().first { it.description.startsWith("Line 1.") }.activate()
            assertEquals(listOf(0), page.touched)
            page.sheet = page.sheet.copy(open = 0)
            assertEquals(listOf("Line 1. It was Monday evening."), open())
        }
    }

    private fun SpokenScreen.open() = nodes().filter { it.chosen }.map { it.description }

    private val SemanticsNode.chosen: Boolean get() = config.getOrNull(SemanticsProperties.Selected) == true

    private companion object {
        const val NORMAL = 1f
        const val FRAME = 32L
        const val WRITING = 160L
        const val BREATHS = 3_000L
        const val LAST = 3
        const val PLACE = "studio.surfaces.statement.place ("
        const val INK = "studio.surfaces.statement.ink ("
    }
}

@Composable
private fun laid(sheet: StatementSheet) =
    statementPage(sheet, {}, Modifier.fillMaxSize().padding(start = 8.dp, top = 8.dp, end = 8.dp))

private fun StatementSheet.write(
    place: Int,
    line: PageLine,
) = copy(places = places.replacingAt(place, places[place].adding(line)))

/** A page somebody writes on while it is on the screen. */
private class OpenPage(
    sheet: StatementSheet,
) {
    var sheet by mutableStateOf(sheet)
    val touched = mutableListOf<Int>()
    private lateinit var frames: BroadcastFrameClock
    val asksForFrames: Boolean get() = frames.hasAwaiters

    fun play(play: SpokenScreen.() -> Unit) =
        spokenScreen({
            StudioTheme(reduceMotion = false) {
                frames = rememberCoroutineScope().coroutineContext[MonotonicFrameClock] as BroadcastFrameClock
                hearingDesk { Box(Modifier.fillMaxSize()) { statementPage(sheet, touched::add) } }
            }
        }, play)

    /** The composables of the page that ran during [work]. */
    @OptIn(InternalComposeTracingApi::class)
    fun traced(work: () -> Unit): List<String> {
        val ran = mutableListOf<String>()
        Composer.setTracer(
            object : CompositionTracer {
                override fun traceEventStart(
                    key: Int,
                    dirty1: Int,
                    dirty2: Int,
                    info: String,
                ) {
                    if (info.startsWith("studio.surfaces.statement.")) ran += info
                }

                override fun traceEventEnd() = Unit

                override fun isTraceInProgress(): Boolean = true
            },
        )
        try {
            work()
        } finally {
            Composer.setTracer(null)
        }
        return ran
    }
}

private fun places(vararg lines: List<PageLine>): PersistentList<PersistentList<PageLine>> =
    lines.map { it.toPersistentList() }.toPersistentList()

private fun ink(
    words: String,
    struck: Boolean = false,
) = PageLine(words, struck)

private val blank =
    StatementSheet(
        "Statement",
        places(emptyList(), emptyList(), emptyList(), emptyList(), emptyList()),
        open = 0,
        head = persistentListOf("Lock and key office, desk two", "Taken down in the words of whoever signs it."),
        foot = persistentListOf("Read through, true, and signed by my own hand."),
    )

internal val struckPage =
    blank.copy(
        places =
            places(
                listOf(ink("It was Monday evening.")),
                listOf(ink("I never opened it.", struck = true), ink("I opened the box.")),
                listOf(ink("The key was in it, and beside the key lay the list with all our names.")),
                emptyList(),
                emptyList(),
            ),
        open = 3,
    )

private val full =
    struckPage.copy(
        places =
            struckPage.places
                .replacingAt(3, persistentListOf(ink("I put it back before eight.")))
                .replacingAt(4, persistentListOf(ink("Nobody saw me."))),
        open = null,
    )

internal val hindiPage =
    StatementSheet(
        "बयान",
        places(
            listOf(ink("सोमवार की शाम थी।")),
            listOf(ink("मैंने डिब्बा नहीं खोला।", struck = true), ink("मैंने डिब्बा खोला।")),
            listOf(ink("चाबी उसी में थी, और चाबी के पास वह सूची रखी थी जिसमें हम सब के नाम लिखे थे।")),
            emptyList(),
        ),
        open = 3,
        head = persistentListOf("चाबी दफ़्तर, मेज़ दो"),
        foot = persistentListOf("पढ़ा, सही पाया, और अपने हाथ से दस्तख़त किया।"),
    )
