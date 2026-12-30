package studio.ui.phone.outside

import studio.engine.director.Pace
import studio.engine.session.Intent
import studio.engine.session.SessionState
import studio.kernel.AppId
import studio.kernel.StoryInstant
import studio.script.model.AppDef
import studio.script.model.ir.Body
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.SysEvent
import studio.ui.phone.NoticePlayback
import studio.ui.phone.NoticeProgram
import studio.ui.phone.notify.NoticeTarget
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** An app that the title only knows by name. What it says can be read as long as he likes, on a page of its own. */
@Suppress("MagicNumber") // Story minutes of a synthetic episode.
internal class OutsidePageTest {
    private val place = OpContext.InApp(AppId("journal"))
    private val chat = NoticePlayback.chat
    private val said = Op.Say(NoticePlayback.sender, Body.Text("Before."))

    private fun notice(
        text: String,
        minute: Long,
        app: String = "Journal",
    ) = Op.Sys(SysEvent("app.notice", mapOf("app" to app, "text" to text)), StoryInstant(minute))

    private val card = notice("Trip card “Summer” · Ona, Tove, Rask · still valid", 361L)
    private val asks = Op.Sys(SysEvent("perm.request", mapOf("app" to "Journal", "perms" to "read your texts")))
    private val outcome = Op.Narrate(listOf("The ticket moves to the top."), null)

    private val app =
        NoticeProgram(emptyList(), true)
            .title.manifest.apps
            .single { it.kind == OUTSIDE }

    /** The phone as far as the story comes by itself. With [follow] it waits where the player is not. */
    private fun <T> after(
        ops: List<Op>,
        follow: Boolean = false,
        check: (SessionState) -> T,
    ): T =
        NoticeProgram(ops, follow).session().use { time ->
            time.director.intent(Intent.SetPace(Pace.INSTANT))
            time.director.intent(Intent.Unlock())
            time.advanceUntilIdle()
            check(time.director.state.value)
        }

    private fun rows(ops: List<Op>): List<AppLine> = after(ops) { it.view.outsideRows(app) }

    @Test
    fun theFirstPartIsTheHeadingAndTheRestStandsThereInFull() {
        val ticket = notice("Your ticket · Norrby 22.10 · track 2", 360L)
        val rows = rows(listOf(Op.Enter(place), ticket, card, asks, outcome, notice("Rain at ten", 362L)))
        val told =
            listOf(
                "Your ticket" to "Norrby 22.10 · track 2",
                "Trip card “Summer”" to "Ona, Tove, Rask · still valid",
                null to "The ticket moves to the top.",
                null to "Rain at ten",
            )
        assertEquals(told, rows.map { it.head to it.text })
        assertEquals(listOf(false, false, true, false), rows.map { it.narrated })
        assertEquals(listOf("06:00", "06:01", null, "06:02"), rows.map { it.minute })
    }

    /** Its banner came in during a conversation, and the page is where the banner leads. */
    @Test
    fun aNoticeThatCameInElsewhereStandsThereTooAndTheNoticeOfAnotherAppDoesNot() {
        val rows = rows(listOf(Op.Enter(chat), said, card, notice("Rain at ten", 362L, app = "Weather")))
        assertEquals(listOf<String?>("Trip card “Summer”"), rows.map { it.head })
    }

    @Test
    fun onHomeItStandsFromItsFirstWordOnAndCountsWhatHeHasNotRead() {
        after(listOf(Op.Enter(chat), said)) { frame ->
            assertTrue(frame.isStillUnknown(app), "its name would tell what is still to come")
        }
        after(listOf(Op.Enter(chat), said, card)) { frame ->
            assertFalse(frame.isStillUnknown(app))
            assertEquals(1, frame.unreadOf(app))
        }
        after(listOf(Op.Enter(place), asks), follow = true) { frame ->
            assertFalse(frame.isStillUnknown(app), "the story waits there")
            assertEquals(1, frame.unreadOf(app))
        }
    }

    /** Two of them share one plugin. Each has its own words, its own number and its own place on Home. */
    @Test
    fun twoAppsFromOutsideKeepToThemselves() {
        val weather = AppDef(AppId("weather"), OUTSIDE, "Weather")
        val rain = notice("Rain at ten", 362L, app = "Weather")
        after(listOf(Op.Enter(chat), said, rain, notice("Rain at six", 363L, app = "Weather"))) { frame ->
            assertEquals(2 to 0, frame.unreadOf(weather) to frame.unreadOf(app))
            assertEquals(false to true, frame.isStillUnknown(weather) to frame.isStillUnknown(app))
            assertEquals(listOf("Rain at ten", "Rain at six"), frame.view.outsideRows(weather).map { it.text })
        }
    }

    @Test
    fun aNoticeStaysAwayFromThePageOnWhichItStands() {
        NoticePlayback(listOf(Op.Enter(chat), card), follow = true).use { playback ->
            fun external() = playback.select().notices.filter { it.context is NoticeTarget.External }
            assertEquals(1, external().size)
            playback.director.focus(place)
            playback.advance()
            assertTrue(external().isEmpty())
        }
    }
}
