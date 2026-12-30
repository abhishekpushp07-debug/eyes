@file:Suppress("MagicNumber") // Numbers of lines, counted by hand.

package studio.surfaces

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.BroadcastFrameClock
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Composer
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.CompositionTracer
import androidx.compose.runtime.InternalComposeTracingApi
import androidx.compose.runtime.MonotonicFrameClock
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toPersistentList
import studio.surfaces.statement.PageLine
import studio.surfaces.statement.Pencilled
import studio.surfaces.statement.PlaceChoice
import studio.surfaces.statement.StatementSheet
import studio.surfaces.statement.statementPage
import studio.ui.kit.StudioTheme
import studio.ui.testkit.ShotConfig

internal fun StatementSheet.write(
    place: Int,
    line: PageLine,
) = copy(places = places.replacingAt(place, places[place].adding(line)))

internal fun choice(
    place: Int,
    vararg words: String,
    standing: Int? = null,
) = PlaceChoice(place, words.mapIndexed { at, it -> Pencilled(at, it, at == standing) }.toPersistentList())

/** A paper in the words of the table for the writers. The screens have no other Hinglish, so a test does not make any up. */
internal fun HearingWords.page(): StatementSheet =
    if (this == HearingWords.ENGLISH) {
        struckPage
    } else {
        with(lexicon) {
            val long = text("hearing.bench.paper", "name" to text("hearing.table.all"))
            struckPage.copy(
                title = text("hearing.record"),
                places =
                    listOf(
                        listOf(PageLine(text("hearing.bench.alone"))),
                        listOf(
                            PageLine(text("hearing.table.laid"), struck = true),
                            PageLine(text("hearing.table.marked")),
                        ),
                        listOf(
                            PageLine(
                                text(
                                    "hearing.chain.proof",
                                    *PROOF,
                                    "title" to text("hearing.record"),
                                    "words" to long,
                                ),
                            ),
                        ),
                        emptyList(),
                    ).map { it.toPersistentList() }.toPersistentList(),
                head = persistentListOf(text("hearing.room.yours")),
                foot = persistentListOf(text("hearing.bench.hand")),
            )
        }
    }

/** What could stand on the fourth line of [page]. */
internal fun HearingWords.choice(): PlaceChoice =
    with(lexicon) {
        val coming = text("hearing.breath.coming", "number" to "4")
        choice(
            3,
            text("hearing.bench.full"),
            "$coming ${text("hearing.room.turn.unnamed")} ${text("hearing.table.laid")}",
        )
    }

private val PROOF = arrayOf("number" to "1", "count" to "2")

/** The narrow phone with the letters of somebody who needs large ones, in a corner of the big screen. */
@Composable
internal fun smallPhone(
    letters: Float = ShotConfig.ACCESSIBLE_FONT,
    content: @Composable () -> Unit,
) = CompositionLocalProvider(LocalDensity provides Density(1f, letters)) {
    Box(Modifier.size(ShotConfig.PhoneSmall.widthDp.dp, ShotConfig.PhoneSmall.heightDp.dp)) { content() }
}

/** A page somebody writes on while it is on the screen. */
internal class OpenPage(
    sheet: StatementSheet,
    private val still: Boolean = false,
    private val letters: Float = 1f,
) {
    var sheet by mutableStateOf(sheet)
    val touched = mutableListOf<Int>()
    private lateinit var frames: BroadcastFrameClock
    val asksForFrames: Boolean get() = frames.hasAwaiters

    fun play(play: SpokenScreen.() -> Unit) =
        spokenScreen({
            StudioTheme(dark = false, reduceMotion = still) {
                frames = rememberCoroutineScope().coroutineContext[MonotonicFrameClock] as BroadcastFrameClock
                hearingDesk { smallPhone(letters) { statementPage(sheet, touched::add, Modifier.fillMaxSize()) } }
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
