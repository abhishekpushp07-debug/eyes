package studio.engine.social

import kotlinx.collections.immutable.persistentSetOf
import org.junit.Test
import studio.engine.CheckedVm
import studio.engine.director.DirectorState
import studio.engine.director.RevealedWorld
import studio.engine.session.SessionState
import studio.engine.session.SessionStatus
import studio.engine.social.Social.PostView
import studio.engine.social.Social.StoryView
import studio.engine.vm.Input
import studio.engine.vm.StoryRows
import studio.engine.world.Inventory
import studio.engine.world.Item
import studio.engine.world.PlayerPin
import studio.engine.world.World
import studio.kernel.AssetId
import studio.kernel.StoryInstant
import studio.script.model.Cast
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.SysEvent
import studio.script.model.story.Comment
import studio.script.model.story.Edit
import studio.script.model.story.EditTable
import studio.script.model.story.Post
import studio.script.model.story.Reel
import studio.script.model.story.SocialTable
import studio.script.model.story.Story
import studio.script.model.story.Tally
import studio.script.model.story.Watcher
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Taken down at 21.00. From that minute on nothing of it counts, talks or burns, and nobody can take it who did not have it. */
@Suppress("MagicNumber")
internal class TakenDownTest {
    private val nine = day(1, 21)
    private val watchers = listOf(Watcher(bo, day(1, 20, 30)), Watcher(ann, day(1, 22)))
    private val post = Post("it", pc(0), likes = listOf(Tally(day(1, 20), 4), Tally(day(1, 22), 90)))
    private val reel = Reel("it", pc(0), AssetId("clip"), AssetId("poster"), "A hand on a door")
    private val story = Story("it", pc(0), minutes = 600, watchers = watchers)
    private val replies = listOf(Comment(pc(1), "it"), Comment(pc(3), "it"))
    private val edits = listOf(Edit(pc(2), pc(0)))
    private val first = PlayerPin(pond, 1, 1)

    private fun feed(
        table: SocialTable,
        minute: StoryInstant,
        vararg kept: PlayerPin,
    ): Social.Feed {
        val lines =
            listOf(
                line(1, day(1, 20, 1), "Home by nine"),
                line(2, day(1, 20, 2), "I saw you", bo),
                FeedLine(PlayerPin(pond, 3, 1), pc(2), Item.Pill(3, nine, SysEvent(Edit.DELETED))),
                line(4, day(1, 21, 5), "Why did you delete it", bo),
            )
        return FeedSource(lines.worded(edits, Cast(emptyList())), listOf(table), minute, kept.toSet()).feed()
    }

    @Test
    fun aPostHasNoNumberAndNoVoiceLeft() {
        for (minute in listOf(day(1, 21, 5), day(1, 22))) {
            val gone = feed(SocialTable(post = listOf(post), comment = replies), minute).entries.single() as PostView
            assertEquals(Social.Change(nine, gone = true), gone.line.change)
            assertNull(gone.likes)
            assertTrue(gone.comments.isEmpty())
        }
        val clip = feed(SocialTable(reel = listOf(reel)), nine).entries.first { it.place == first } as PostView
        assertNull(clip.reel, "its words told what was to be seen")
    }

    @Test
    fun whatHeKeptStandsAsItStoodInTheLastMinute() {
        val feed = feed(SocialTable(post = listOf(post), comment = replies), day(1, 22), first)
        val kept = feed.kept.single() as PostView
        assertEquals("Home by nine", kept.words)
        assertEquals(4, kept.likes)
        assertEquals(listOf("I saw you"), kept.comments.map { it.words })
        assertNull((feed.entries.single() as PostView).line.body, "the feed itself has it no longer")
    }

    @Test
    fun aStoryEndsInTheMinuteItIsTakenDown() {
        val table = SocialTable(story = listOf(story), comment = replies)
        for (minute in listOf(day(1, 21, 5), day(1, 23), day(2, 20, 59))) {
            val ring = feed(table, minute).stories.single()
            assertFalse(ring.up)
            assertTrue(ring.takenDown)
            assertEquals(nine, ring.endsAt)
            assertEquals(emptyList(), ring.watchers + ring.comments)
        }
        assertTrue(feed(table, day(2, 21)).stories.isEmpty(), "the ring stands for one day from then on")
    }

    @Test
    fun aStoryHeKeptIsStillOnItsPlaceWithItsWords() {
        val table = SocialTable(story = listOf(story), comment = replies)
        val feed = feed(table, day(1, 23), first)
        for (kept in listOf(feed.stories.single(), feed.kept.single() as StoryView)) {
            assertEquals("Home by nine", kept.words)
            assertTrue(kept.line.kept && !kept.up)
            assertEquals(listOf(bo), kept.watchers.map { it.who })
            assertEquals(listOf("I saw you"), kept.comments.map { it.words })
        }
    }

    @Test
    fun whatHadRunOutAlreadyWasNotTakenDown() {
        val short = SocialTable(story = listOf(story.copy(minutes = 30)))
        val ring = feed(short, day(1, 22)).stories.single()
        assertEquals(day(1, 20, 31), ring.endsAt)
        assertFalse(ring.takenDown)
    }

    @Test
    fun nobodyCanTakeWhatIsNoLongerThereAndEverybodyCanLetGo() {
        val gone = arrayOf(say("Home by nine", day(1, 20, 1)), Op.Sys(SysEvent(Edit.DELETED), nine))
        val edit = EditTable(listOf(Edit(pc(2), pc(1))))
        val posts = SocialTable(post = listOf(post.copy(at = pc(1))))
        val stories = SocialTable(story = listOf(story.copy(at = pc(1))))
        val ended = SocialTable(story = listOf(story.copy(at = pc(1), minutes = 30)))
        assertEquals(Input.SavePin(pond, 1), keep(posts, EditTable(), gone.first()))
        for ((table, edits) in listOf(posts to edit, stories to edit, ended to EditTable())) {
            assertNull(keep(table, edits, *gone))
            assertEquals(Input.DropPin(pond, 1), keep(table, edits, *gone, kept = first))
        }
    }

    private fun keep(
        table: SocialTable,
        edits: EditTable,
        vararg ops: Op,
        kept: PlayerPin? = null,
    ): Input? {
        val pack = pack(1, listOf(Op.Enter(OpContext.InThread(pond)), *ops, Op.Lock("Night", true)), table, edits)
        val step = CheckedVm.run(pack, World.start(villageTitle, pack))
        val pins = Inventory(playerPins = persistentSetOf(*listOfNotNull(kept).toTypedArray()))
        val world = step.world.copy(inventory = pins)
        val view = RevealedWorld(world, world.seq, pack, StoryRows.Builder().record(step).build())
        val frame =
            SessionState(view, DirectorState(revealed = view.revealed, locked = false), SessionStatus.PLAYING)
        val feed = Social.feed(frame, square)
        val thing: Social.Thing = feed.stories.firstOrNull() ?: feed.entries.first { it.place == first } as PostView
        return Social.keep(frame, thing.line)
    }
}
