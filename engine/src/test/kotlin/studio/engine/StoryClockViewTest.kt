package studio.engine

import studio.engine.director.RevealedWorld
import studio.engine.vm.Block
import studio.engine.vm.Input
import studio.engine.world.World
import studio.kernel.StoryClock
import studio.kernel.StoryDate
import studio.kernel.StoryInstant
import studio.kernel.ThreadId
import studio.script.model.Cast
import studio.script.model.ThreadDef
import studio.script.model.ThreadKind
import studio.script.model.ir.Body
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.SayMeta
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

internal class StoryClockViewTest {
    private val fixture = sample(referenceId)
    private val title = fixture.first
    private val pack = fixture.second

    @Test
    fun packMetadataBeforeTheFirstRevealDoesNotInventARevealedMinute() {
        val world = World.start(title, pack)
        val opening = RevealedWorld(world, NONE, pack)
        assertEquals(pack.header.date, opening.episodeDate)
        assertEquals("06:00", opening.openingMinute?.clock?.format())
        assertNull(opening.storyClock)
        assertNull(opening.storyDate)
        assertNull(RevealedWorld(world, NONE).episodeDate)
        assertNull(RevealedWorld(world, NONE).openingMinute)
    }

    @Test
    fun episodeOneTracksTheFourOpeningTimesOnlyAsTheirItemsAppear() {
        val opening = CheckedVm.run(pack, World.start(title, pack))
        assertEquals(Block.NeedsSend, opening.block)
        val sent = validStep(pack, opening.world, Input.Send).world
        val clocks = listOf("06:00", "06:41", "06:41", "06:42", "06:44")
        var previous = RevealedWorld(sent, NONE)
        assertNull(previous.firstStoryTime)
        assertNull(previous.storyClock)
        assertNull(previous.storyDate)
        for ((index, clock) in clocks.withIndex()) {
            val view = RevealedWorld(sent, index.inc())
            assertEquals(clock, previous.nextTimed?.clock?.format())
            assertEquals(clocks.first(), view.firstStoryTime?.clock?.format())
            assertEquals(clock, view.storyClock?.clock?.format())
            assertEquals(pack.header.date, view.storyDate)
            previous = view
        }
    }

    @Test
    fun archiveDateIsSkippedInBothDirectionsAcrossThreadsAndScenes() {
        val live = title.cast.threads.first { it.kind == ThreadKind.CHAT }
        val id = ThreadId("old-messages")
        val archive = ThreadDef(id, "Archive", ThreadKind.ARCHIVE, "Archive", live.host, live.members)
        val cast = Cast(title.cast.contacts, title.cast.threads + archive)
        val author = live.members.first { it != World.start(title, pack).player }
        val first = StoryInstant(pack.header.date, StoryClock(NOON))
        val earlier = StoryInstant(StoryDate(ARCHIVE_YEAR, JANUARY, FIRST), StoryClock(NOON))
        val next = first + MINUTE
        val ops =
            listOf(
                Op.Enter(OpContext.InThread(live.id)),
                Op.Say(author, Body.Text("Current"), first),
                Op.Enter(OpContext.InThread(id)),
                Op.Say(author, Body.Text("Archived"), earlier),
                Op.Enter(OpContext.InScene),
                Op.Narrate(listOf("Later"), next),
                Op.Lock("End", true),
            )
        val episode = EpisodePack(pack.header, ops)
        val world = CheckedVm.run(episode, World.start(title.copy(cast = cast), episode)).world
        for (seq in FIRST until world.seq) {
            val shown = RevealedWorld(world, seq)
            assertEquals(first, shown.firstStoryTime)
            assertEquals(first, shown.storyClock)
            assertEquals(next, shown.nextTimed)
        }
        val done = RevealedWorld(world, world.seq)
        assertEquals(next, done.storyClock)
        assertNull(done.nextTimed)
    }

    @Test
    fun datedMessageInARegularChatLeavesUndatedRepliesOnTheLiveClock() = checkDateOnly(ThreadKind.CHAT)

    @Test
    fun datedMessageInAnArchiveLeavesUndatedRepliesOnTheLiveClock() = checkDateOnly(ThreadKind.ARCHIVE)

    private fun checkDateOnly(kind: ThreadKind) {
        val live = title.cast.threads.first { it.kind == ThreadKind.CHAT }
        val id = ThreadId("old-messages")
        val old = ThreadDef(id, "Old", kind, "Old", live.host, live.members)
        val cast = Cast(title.cast.contacts, title.cast.threads + old)
        val author = live.members.first { it != World.start(title, pack).player }
        val now = StoryInstant(pack.header.date, StoryClock(NOON))
        val dated = StoryInstant(StoryDate(ARCHIVE_YEAR, JANUARY, FIRST), StoryClock(NONE))
        val midnight = now + NOON.toLong()
        val ops =
            listOf(
                Op.Enter(OpContext.InThread(live.id)),
                Op.Say(author, Body.Text("Now"), now),
                Op.Enter(OpContext.InThread(id)),
                Op.Say(author, Body.Text("Old"), dated, SayMeta(dated = true)),
                Op.Enter(OpContext.InThread(live.id)),
                Op.Say(author, Body.Text("Reply")),
                Op.Say(author, Body.Text("Midnight"), midnight),
                Op.Lock("End", true),
            )
        val episode = EpisodePack(pack.header, ops)
        val world = CheckedVm.run(episode, World.start(title.copy(cast = cast), episode)).world
        val oldMessage =
            world.threads
                .getValue(id)
                .items
                .single()
        assertEquals(dated, oldMessage.at)
        assertEquals(now, RevealedWorld(world, FIRST).nextTimed)
        assertEquals(now, RevealedWorld(world, oldMessage.seq).storyClock)
        assertEquals(
            now,
            world.threads
                .getValue(live.id)
                .items[FIRST]
                .at,
        )
        assertEquals(midnight, world.clock)
    }

    private companion object {
        const val NONE = 0
        const val FIRST = 1
        const val MINUTE = 1L
        const val NOON = 720
        const val ARCHIVE_YEAR = 2026
        const val JANUARY = 1
    }
}
