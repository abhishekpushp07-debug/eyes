package studio.engine.query

import kotlinx.collections.immutable.persistentMapOf
import studio.engine.director.DirectorMode
import studio.engine.director.DirectorState
import studio.engine.director.Receipt
import studio.engine.director.Typing
import studio.engine.query.Watch.Sign.AGAIN
import studio.engine.query.Watch.Sign.ALONE
import studio.engine.session.SessionState
import studio.engine.session.SessionStatus
import studio.engine.vm.Input
import studio.engine.world.Item
import studio.kernel.ContactId
import studio.kernel.StoryClock
import studio.kernel.StoryDate
import studio.kernel.StoryInstant
import studio.kernel.ThreadId
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.SayMeta
import studio.script.model.story.WatchRule
import studio.script.model.story.WatchWay
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

// The numbers are items and ops of the small stories written beside them.
@Suppress("MagicNumber")
internal class WatchSignsTest {
    private val online = pill("presence.online", "who" to "Ona")
    private val away = pill("presence.seen", "who" to "Ona", "when" to "9:05")

    private fun played(
        rules: List<WatchRule>,
        vararg ops: Op,
        thread: ThreadId = ONA_CHAT,
    ): WatchStory {
        val story = WatchStory(rules, listOf(inThread(thread)) + ops)
        while (story.waitsForSend) story.play(Input.Send)
        return story
    }

    /** One letter for each item: g for the second "online", l for the one without her, a point for none. */
    private fun WatchStory.signs(thread: ThreadId = ONA_CHAT): String =
        (1..world.seq).joinToString("") {
            when (at(it).sign(thread)) {
                AGAIN -> "g"
                ALONE -> "l"
                null -> "."
            }
        }

    @Test
    fun herOwnPresenceDecidesBetweenAgainAndAlone() {
        val linked = listOf(rule())
        assertEquals(".g.", played(linked, online, say(PLAYER), say(ONA)).signs())
        assertEquals(".l.", played(linked, away, say(PLAYER), say(ONA)).signs())
        assertEquals("l.", played(linked, say(PLAYER), say(ONA)).signs())
        assertEquals("lgl", played(linked, say(PLAYER), online, away).signs(), "she comes and goes while it stands")
        val typing =
            played(linked, say(PLAYER)).at { screen ->
                val here = OpContext.InThread(ONA_CHAT)
                screen.copy(typing = persistentMapOf(here to Typing(here, ONA)))
            }
        assertEquals(AGAIN, typing.sign(ONA_CHAT))
    }

    @Test
    fun aSignStandsUntilSomethingHappensOnTheLine() {
        val linked = listOf(rule())
        val told = Op.Narrate(listOf("Nobody answers."))
        assertEquals("lll", played(linked, say(PLAYER), told, pill("typing.start", "who" to "Ona")).signs())
        assertEquals("ll", played(linked, say(PLAYER), say(PLAYER)).signs())
        assertEquals("l.", played(linked, say(PLAYER), pill("call.missed", "who" to "Ona")).signs())
        assertEquals("l.", played(linked, say(PLAYER), pill("msg.deleted", "who" to "Ona")).signs())
        assertEquals(
            "lll",
            played(linked, say(PLAYER), pill("reminder"), pill("app.notice")).signs(),
            "not in this chat",
        )
        val taken = played(linked, say(PLAYER), say(PLAYER))
        assertNull(
            taken.deleting(ONA_CHAT, 2).sign(ONA_CHAT),
            "the one before does not light up again",
        )
        val monday = StoryInstant(StoryDate(2020, 3, 2), StoryClock(1_430))
        val elsewhere = arrayOf(inThread(TOVE_CHAT), say(TOVE, at = monday + 700L), say(TOVE, at = monday + 1_500L))
        assertEquals("lll", played(linked, say(PLAYER, at = monday), *elsewhere).signs(), "the next day")
    }

    @Test
    fun severalWatchersAreStillOneSignAndTheOtherRoadsShowNothing() {
        val two = listOf(rule(), rule("desk", TOVE))
        assertEquals("l", played(two, say(PLAYER)).signs())
        for (way in listOf(WatchWay.GRANTED, WatchWay.IN_HAND)) {
            assertEquals(".", played(listOf(rule(way = way)), say(PLAYER)).signs())
        }
        assertEquals(".", played(listOf(rule(through = PLAYER)), say(PLAYER)).signs())
        assertEquals(".", played(listOf(rule(through = TOVE)), say(PLAYER)).signs())
        assertEquals("l", played(two + rule("app", way = WatchWay.GRANTED), say(PLAYER)).signs())
    }

    @Test
    fun onlyAChatWithOnePersonHasAStatusLine() {
        val all = listOf(ONA_CHAT, CLUB, ONA_SMS, OLD_CHAT, UNKNOWN)
        val rules = listOf(ONA, STRANGER).map { rule(it.value, through = it, threads = all) }
        val shown = all.filter { played(rules, say(PLAYER), thread = it).signs(it) != "." }
        assertEquals(listOf(ONA_CHAT), shown)
    }

    @Test
    fun aShutWindowShowsNothing() {
        val cut = question("CUT" to emptyList())
        val ops = listOf(inThread(ONA_CHAT), say(PLAYER), Op.Ask(0), say(PLAYER))
        val story = WatchStory(listOf(rule(given = "-CUT")), ops, listOf(cut)).play(Input.Send)
        assertEquals(ALONE, story.at().sign(ONA_CHAT))
        story.play(Input.Choose(0, 0), Input.Send)
        assertEquals("...", story.signs(), "it goes with the answer, before the next item")
        assertEquals(".l", played(listOf(rule(from = 2)), say(PLAYER), say(PLAYER)).signs())
        assertEquals("l.", played(listOf(rule(until = 2)), say(PLAYER), say(PLAYER)).signs())
        assertEquals(".", played(emptyList(), say(PLAYER)).signs())
    }

    @Test
    fun theSignOfAnAnsweredMessageMayStayUntilTheWindowShuts() {
        fun WatchStory.stays(message: Int) = (1..world.seq).map { at(it).stays(ONA_CHAT, message) }
        val answered = arrayOf(say(PLAYER), say(ONA), say(PLAYER))
        assertEquals(listOf(true, true, true), played(listOf(rule()), *answered).stays(1))
        assertEquals(
            listOf(false, true, true),
            played(listOf(rule()), *answered.drop(1).toTypedArray(), say(ONA)).stays(2),
        )
        assertEquals(listOf(true, false, false), played(listOf(rule(until = 2)), *answered).stays(1))
        assertEquals(List(3) { false }, played(listOf(rule()), *answered).stays(2), "her own message has no sign")
        assertEquals(List(3) { false }, played(listOf(rule(way = WatchWay.IN_HAND)), *answered).stays(1))
        val gone = pill("contact.gone", "who" to "Ona")
        assertEquals(listOf(true, false), played(listOf(rule()), say(PLAYER), gone).stays(1))
        val ended = played(listOf(rule()), say(PLAYER)).run { of(frame().copy(status = SessionStatus.EPISODE_ENDED)) }
        assertEquals(false, ended.stays(ONA_CHAT, 1))
    }

    @Test
    fun aWindowThatOpensLaterShowsOnlyWhatItCanScrollBackTo() {
        val opens = pill("watch.opened", "rule" to "lamp")
        assertEquals("..", played(listOf(rule(from = 9)), say(PLAYER), opens).signs())
        assertEquals(".l", played(listOf(rule(from = 9, past = true)), say(PLAYER), opens).signs())
        val old = say(PLAYER, meta = SayMeta(dated = true))
        assertEquals(".", played(listOf(rule()), old).signs(), "an old message is not sent now")
        assertNull(played(listOf(rule())).at(0).sign(ONA_CHAT))
    }

    @Test
    fun noSignOutsideAPlayingEpisodeNorForAnAccountThatIsGone() {
        val story = played(listOf(rule()), say(PLAYER))
        for (status in SessionStatus.entries) {
            val shown = story.of(story.frame().copy(status = status)).sign(ONA_CHAT)
            assertEquals(ALONE.takeIf { status == SessionStatus.PLAYING }, shown)
        }
        val paused = story.at { it.copy(mode = DirectorMode.PAUSED, locked = true) }
        assertEquals(ALONE, paused.sign(ONA_CHAT), "it is still there when the phone is taken up again")
        val gone = pill("contact.gone", "who" to "Ona")
        assertEquals("l..", played(listOf(rule()), say(PLAYER), gone, say(PLAYER)).signs())
    }

    @Test
    fun readingAndRestoringChangeNoSign() {
        val story = played(listOf(rule()), online, say(PLAYER), say(ONA), say(PLAYER), away)
        assertEquals(".g.gl", story.signs())
        assertEquals(story.signs(), story.replayed().signs())
        val scrolled = story.frame(4).copy(readThrough = persistentMapOf(ONA_CHAT to 1))
        assertEquals(AGAIN, story.of(scrolled).sign(ONA_CHAT))
    }

    @Test
    fun aMessageReadThroughHerAccountStaysRead() {
        val delivered = { screen: DirectorState ->
            screen.copy(
                receipts =
                    persistentMapOf(
                        1 to Receipt.DELIVERED,
                        3 to Receipt.SENT,
                    ),
            )
        }
        val story = played(listOf(rule(until = 3)), say(PLAYER), say(ONA), say(PLAYER))
        val now = story.at(change = delivered)
        assertEquals(listOf(Receipt.READ, null, Receipt.SENT), (1..3).map { now.receipt(ONA_CHAT, it) })
        val group = played(listOf(rule(threads = listOf(CLUB))), say(PLAYER), thread = CLUB).at(change = delivered)
        assertEquals(Receipt.DELIVERED, group.receipt(CLUB, 1))
        val app = played(listOf(rule(way = WatchWay.GRANTED)), say(PLAYER)).at(change = delivered)
        assertEquals(Receipt.DELIVERED, app.receipt(ONA_CHAT, 1))
        assertNull(now.receipt(ONA_CHAT, 99))
    }

    @Test
    fun aDeviceOnThePlayersOwnAccountOpensTheBadge() {
        val mine = listOf(rule(through = PLAYER, threads = listOf(ONA_CHAT, CLUB, OLD_CHAT), until = 4))
        val story = played(mine, say(ONA), say(PLAYER), say(ONA), say(ONA))

        fun opened(frame: SessionState) = story.of(frame).openedElsewhere(ONA_CHAT)
        assertEquals(2, opened(story.frame()))
        assertEquals(3, story.frame().unreadCount(ONA_CHAT), "the number itself never shrinks")
        val read = { seq: Int -> story.frame().copy(readThrough = persistentMapOf(ONA_CHAT to seq)) }
        assertEquals(listOf(1, 1, 0), (1..3).map { opened(read(it)) })
        assertEquals(0, opened(story.frame().copy(status = SessionStatus.EPISODE_ENDED)))
        assertEquals(1, played(mine, say(ONA), thread = CLUB).at().openedElsewhere(CLUB))
        assertEquals(0, played(mine, say(ONA), thread = OLD_CHAT).at().openedElsewhere(OLD_CHAT))
        val scrolls = played(listOf(rule(through = PLAYER, past = true)), say(ONA))
        val seeded = scrolls.rows(ONA_CHAT) { rows -> rows.map { (it as Item.Bubble).copy(seq = -3) } + rows }
        assertEquals(1, opened(seeded), "old messages are on no badge")
        val others = listOf(rule(), rule("app", through = PLAYER, way = WatchWay.GRANTED))
        assertEquals(0, played(others, say(ONA)).at().openedElsewhere(ONA_CHAT))
    }
}
