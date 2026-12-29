package studio.panel

import kotlinx.serialization.json.Json
import org.junit.Test
import studio.engine.session.Intent
import studio.engine.session.SessionStatus
import studio.engine.vm.Input
import kotlin.test.assertEquals

/** One input for each line, in the form the save itself uses. */
internal fun inputs(lines: String): List<Input> =
    lines.lines().filter(String::isNotBlank).map { Json.decodeFromString(Input.serializer(), it) }

internal fun MiniPhone.playAll(lines: String): Unit = inputs(lines).forEach(::play)

/** `miss 18 tool` : the kind, the line and what else the record says, without edition and day. */
internal fun PanelRecord.brief(): String {
    val rest =
        when (this) {
            is PanelRecord.Stop -> away
            is PanelRecord.Miss -> listOfNotNull(how, option).joinToString(" ")
            is PanelRecord.Solved -> "hint $hint".takeUnless { hint == NO_HINT }
            else -> null
        }
    return listOfNotNull(this::class.simpleName, at.line, rest).joinToString(" ").lowercase()
}

private const val NO_HINT = 0
private const val AN_HOUR_OR_TWO = 2L
private const val OVERNIGHT = 14L
private const val A_WEEKEND = 60L

internal const val FIRST_CHAT = """
    {"type":"choose","interaction":0,"option":0}
    {"type":"choose","interaction":1,"option":0}
"""
internal const val TWO_WRONG_TIMES = """
    {"type":"submit","interaction":2,"target":{"type":"time","from":"23:58","to":"23:58"}}
    {"type":"submit","interaction":2,"target":{"type":"time","from":"00:03","to":"00:03"}}
"""
internal const val HINT_AND_RIGHT_TIME = """
    {"type":"hint","interaction":2}
    {"type":"submit","interaction":2,"target":{"type":"time","from":"23:48","to":"23:48"}}
"""
internal const val PICTURES_AND_SEARCH = """
    {"type":"submit","interaction":3,"target":{"type":"hotspot","asset":"return-gate","region":"cart"}}
    {"type":"submit","interaction":3,"target":{"type":"hotspot","asset":"return-gate","region":"hatch"}}
    {"type":"submit","interaction":4,"target":{"type":"text","folded":"nowhere"}}
    {"type":"submit","interaction":4,"target":{"type":"text","folded":"hatch"}}
"""
internal const val PROOF_AND_PAGE = """
    {"type":"present","interaction":5,"pin":"P02"}
    {"type":"present","interaction":5,"pin":"P01"}
    {"type":"present","interaction":5,"pin":"P03"}
    {"type":"fill","page":0,"values":[0,1]}
"""

class PanelSessionTest {
    private val wholeRoad =
        """
        solved 6
        solved 14
        miss 18 tool
        miss 18 tool
        left 18
        stop 18 day
        solved 18 hint 1
        miss 40 tool
        solved 40
        miss 41 typed
        solved 41
        left 44
        stop 44 longer
        miss 44 proof
        miss 44 proof
        solved 44
        finished 56
        """.trimIndent().lines()

    private fun playThrough(kept: Kept) {
        MiniPhone(kept).run {
            playAll(FIRST_CHAT + TWO_WRONG_TIMES)
            leaveFor(OVERNIGHT)
        }
        MiniPhone(kept).run {
            playAll(HINT_AND_RIGHT_TIME + PICTURES_AND_SEARCH)
            leaveFor(A_WEEKEND)
        }
        MiniPhone(kept).use {
            it.playAll(PROOF_AND_PAGE)
            assertEquals(SessionStatus.EPISODE_ENDED, it.state.status)
        }
    }

    @Test
    fun thePracticeTitleGivesWhatReallyHappened() {
        val kept = Kept()
        playThrough(kept)
        assertEquals(wholeRoad, kept.records.map { it.brief() })
    }

    @Test
    fun playedAgainFromAnOldSaveItGivesNothingTwice() {
        val early = Kept()
        MiniPhone(early).run {
            playAll(FIRST_CHAT)
            leaveFor(AN_HOUR_OR_TWO)
        }
        val kept = Kept()
        playThrough(kept)
        kept.save.takeBack(early.save)
        MiniPhone(kept).run {
            playAll(TWO_WRONG_TIMES + HINT_AND_RIGHT_TIME + PICTURES_AND_SEARCH)
            leaveFor(A_WEEKEND)
        }
        MiniPhone(kept).use { it.playAll(PROOF_AND_PAGE) }
        assertEquals(wholeRoad, kept.records.map { it.brief() })
    }

    @Test
    fun startedAgainInTheMiddleItGivesNothingTwice() {
        val kept = Kept()
        MiniPhone(kept).use { phone ->
            phone.playAll(FIRST_CHAT + TWO_WRONG_TIMES + HINT_AND_RIGHT_TIME)
            val once = kept.records.toList()
            phone.act(Intent.Route("title", null, phone.state.playback))
            phone.act(Intent.RestartEpisode)
            phone.follow()
            phone.playAll(FIRST_CHAT + TWO_WRONG_TIMES + HINT_AND_RIGHT_TIME)
            assertEquals(once, kept.records)
        }
    }
}
