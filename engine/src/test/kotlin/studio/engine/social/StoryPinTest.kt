package studio.engine.social

import kotlinx.collections.immutable.persistentSetOf
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import studio.engine.CheckedVm
import studio.engine.director.DirectorState
import studio.engine.director.RevealedWorld
import studio.engine.session.SessionState
import studio.engine.session.SessionStatus
import studio.engine.vm.Input
import studio.engine.vm.StoryRows
import studio.engine.world.Inventory
import studio.engine.world.PlayerPin
import studio.engine.world.World
import studio.kernel.PinId
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.PinDef
import studio.script.model.ir.SysEvent
import studio.script.model.story.Edit
import studio.script.model.story.EditTable
import studio.script.model.story.Post
import studio.script.model.story.SocialTable
import studio.script.model.story.Story
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** The order of P63.03: kept "by a pin of the story whose source is this line, it stands under Kept for ever". */
@Suppress("MagicNumber")
internal class StoryPinTest {
    private val cuff = PinId("CUFF")
    private val sleeve = PlayerPin(pond, 1, 1)

    /** Her story is over when she writes again, and only then is he handed the pin. */
    private val night =
        handed(
            pack(
                1,
                listOf(
                    Op.Enter(OpContext.InThread(pond)),
                    say(SLEEVE, day(1, 20)),
                    say("Still up", day(1, 21, 30)),
                    Op.Grant(cuff),
                    say("Good night", day(1, 22)),
                    Op.Lock("Night", true),
                ),
                SocialTable(story = listOf(Story("sleeve", pc(1), minutes = 60))),
            ),
        )

    private fun handed(pack: EpisodePack): EpisodePack {
        val source = JsonPrimitive("""message($pond, 20:00, "$SLEEVE")""")
        val grant = "pin.${pack.ops.indexOfFirst { it is Op.Grant }}" to JsonObject(mapOf("source" to source))
        val pins = listOf(PinDef(cuff, "A cuff", ""))
        return EpisodePack(pack.header, pack.ops, pins = pins, direction = pack.direction + grant)
    }

    private fun played(
        pack: EpisodePack,
        upTo: Int? = null,
        bag: (Inventory) -> Inventory = { it },
    ): SessionState {
        val step = CheckedVm.run(pack, World.start(villageTitle, pack))
        val world = step.world.copy(inventory = bag(step.world.inventory))
        val view = RevealedWorld(world, upTo ?: world.seq, pack, StoryRows.Builder().record(step).build())
        return SessionState(view, DirectorState(revealed = view.revealed, locked = false), SessionStatus.PLAYING)
    }

    private fun SessionState.feed(past: Social.Past = Social.Past.None) = Social.feed(this, square, past)

    @Test
    fun whatTheStoryKeptForHimStandsUnderKeptToo() {
        val frame = played(night)
        assertEquals(
            setOf(cuff),
            frame.view.raw.inventory.pins.keys,
        )
        assertEquals(listOf(SLEEVE), frame.feed().kept.map { it.words })
        val story = frame.feed().stories.single()
        assertTrue(story.line.kept && story.words == SLEEVE && !story.up)
    }

    /** The machine is ahead of what he sees. A pin that has not come to him yet must not tell him what he missed. */
    @Test
    fun aPinHeHasNotSeenYetKeepsNothing() {
        val before = played(night, upTo = 2).feed()
        assertEquals(emptyList(), before.kept)
        assertFalse(SLEEVE in before.toString())
        assertEquals(listOf(SLEEVE), played(night, upTo = 3).feed().kept.map { it.words })
    }

    @Test
    fun nobodyCanLetGoWhatTheStoryGave() {
        val frame = played(night)
        assertNull(
            Social.keep(
                frame,
                frame
                    .feed()
                    .kept
                    .single()
                    .line,
            ),
        )
        val both = played(night) { it.copy(playerPins = persistentSetOf(sleeve)) }
        assertNull(
            Social.keep(
                both,
                both
                    .feed()
                    .kept
                    .single()
                    .line,
            ),
            "he took it too",
        )
        val other =
            frame
                .feed()
                .entries
                .filterIsInstance<Social.PostView>()
                .single { it.words == "Still up" }
        assertEquals(Input.SavePin(pond, 2), Social.keep(frame, other.line), "his own hand is free as before")
    }

    /** He takes the pin along with its number. In the morning another line has that number, or even the same words. */
    @Test
    fun heHasItInTheMorningTooAndNothingElseWithIt() {
        val evening = played(night)
        val morning =
            pack(
                2,
                listOf(
                    Op.Enter(OpContext.InThread(pond)),
                    say(SLEEVE, day(2, 20)),
                    say("Again", day(2, 20, 5)),
                    say("And again", day(2, 20, 10)),
                    Op.Lock("Night", true),
                ),
            )
        val feed = played(morning) { evening.view.raw.inventory }.feed(Social.Past(listOf(evening.view)))
        assertEquals(listOf(sleeve), feed.kept.map { it.line.place })
        assertEquals(SLEEVE, feed.kept.single().words)
        val posts = feed.entries.filterIsInstance<Social.PostView>()
        assertTrue(posts.any { it.words == SLEEVE }, "she says it again")
        assertEquals(emptyList(), posts.filter { it.line.kept })
    }

    @Test
    fun heHasTheWordsThePinNamesAndMayTakeTheNewOnesHimself() {
        val changed =
            pack(
                1,
                listOf(
                    Op.Enter(OpContext.InThread(pond)),
                    say(SLEEVE, day(1, 20)),
                    Op.Grant(cuff),
                    Op.Sys(SysEvent(Edit.EDITED, mapOf(Edit.WORDS to "Look at this coat")), day(1, 20, 5)),
                    Op.Lock("Night", true),
                ),
                SocialTable(post = listOf(Post("sleeve", pc(1)))),
                EditTable(listOf(Edit(pc(3), pc(1)))),
            )
        val frame = played(handed(changed))
        assertEquals(listOf(SLEEVE), frame.feed().kept.map { it.words })
        val posts = frame.feed().entries.filterIsInstance<Social.PostView>()
        val now = posts.single { it.id == "sleeve" }
        assertEquals("Look at this coat", now.words)
        assertTrue(now.line.kept)
        assertEquals(Input.SavePin(pond, 3), Social.keep(frame, now.line))
        val first = frame.feed().kept.single()
        assertNull(Social.keep(frame, first.line), "the first words are his for good")
    }

    private companion object {
        const val SLEEVE = "Look at this sleeve"
    }

    /** What the second evening gives is a line of the second evening. */
    @Test
    fun aLaterEveningGivesToo() {
        val later =
            pack(
                2,
                listOf(
                    Op.Enter(OpContext.InThread(pond)),
                    say(SLEEVE, day(2, 20)),
                    Op.Grant(cuff),
                    say("Good night", day(2, 22)),
                    Op.Lock("Night", true),
                ),
            )
        val kept = played(handed(later)).feed().kept
        assertEquals(listOf(PlayerPin(pond, 1, 2)), kept.map { it.line.place })
    }

    /** A pin may name a line of last night that came down, or one his road never said. "Kept" has no words that never stood here. */
    @Test
    fun aPinBringsNoWordsHeNeverHad() {
        fun evening(
            number: Int,
            vararg ops: Op,
            edits: EditTable = EditTable(),
        ) = pack(number, listOf(Op.Enter(OpContext.InThread(pond)), *ops, Op.Lock("Night", true)), edits = edits)
        val gone = Op.Sys(SysEvent(Edit.DELETED), day(1, 21))
        val last = say("Good night", day(1, 22))
        val before = evening(1, say(SLEEVE, day(1, 20)), gone, last, edits = EditTable(listOf(Edit(pc(2), pc(1)))))
        val today = played(handed(evening(2, say("Good morning", day(2, 8)), Op.Grant(cuff), say("Well?", day(2, 9)))))
        assertEquals(setOf(cuff), today.view.raw.inventory.pins.keys)
        for (past in listOf(Social.Past.None, Social.Past(listOf(played(before).view)))) {
            val feed = today.feed(past)
            assertEquals(emptyList(), feed.kept)
            assertFalse(SLEEVE in feed.toString())
        }
    }
}
