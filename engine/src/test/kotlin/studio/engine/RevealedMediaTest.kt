package studio.engine

import studio.engine.director.RevealLoop
import studio.engine.director.RevealedWorld
import studio.engine.query.MediaDetails
import studio.engine.query.MediaItemKey
import studio.engine.query.MediaPreview
import studio.engine.query.MediaProjection
import studio.engine.query.revealedItem
import studio.engine.query.threadPreview
import studio.engine.vm.Block
import studio.engine.world.Item
import studio.engine.world.World
import studio.kernel.AssetId
import studio.kernel.ThreadId
import studio.kernel.TitleId
import studio.script.model.LexKeys
import studio.script.model.Lexicons
import studio.script.model.ir.Body
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.SysEvent
import studio.testkit.VirtualDirector
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

// Row positions refer to this test's delivered messages. The VM assigns their actual sequence numbers.
@Suppress("MagicNumber")
internal class RevealedMediaTest {
    private val fixture = sample()
    private val start = World.start(fixture.first, fixture.second)
    private val sender =
        start.cast.contacts
            .first { it.id != start.player }
            .id
    private val thread =
        start.cast.threads
            .first { sender in it.members }
            .id
    private val query = MediaProjection(Lexicons.defaults)
    private val world = deliver()
    private val items = world.threads.getValue(thread).items

    @Test
    fun aDirectorNoticeDoesNotAuthorizeTheCaptionOrPlaceBinding() {
        val title = fixture.first.copy(lexicon = mapOf(LexKeys.NOTICE_LOCATION to "Place shared"))
        val context = OpContext.InThread(thread)
        val place = Body.Media("location.pin", caption = "West")
        val ops = listOf(Op.Enter(context), Op.Say(sender, place), Op.Lock("Stop", true))
        val pack = EpisodePack(fixture.second.header, ops)
        val step = CheckedVm.run(pack, World.start(title, pack))
        val snapshot = step.world
        val item =
            snapshot.threads
                .getValue(thread)
                .items
                .single()
        val target = MediaItemKey(snapshot.episode, thread, item)
        VirtualDirector({ scope, clock -> RevealLoop(scope, title, pack, clock) }, { it.state }).use { time ->
            val loop = time.director
            loop.onStep(step)
            time.advanceUntilIdle()
            val waiting = time.timeline().first { it.state.notices.isNotEmpty() }.state
            val notice = waiting.notices.single()
            assertEquals(item.seq, notice.seq)
            assertEquals("Place shared", notice.preview)
            val before = RevealedWorld(snapshot, waiting.revealed, pack)
            assertNull(query.revealedItem(before, target) { error("Hidden place") })
            loop.unlock(notice)
            time.advanceUntilIdle()
            val visible = RevealedWorld(snapshot, loop.state.value.revealed, pack)
            val preview = query.revealedItem(visible, target) { MediaDetails(place = "Square") }
            assertEquals(MediaPreview("location", "Location Square — West"), preview)
        }
    }

    @Test
    fun directorPrefixRejectsEqualReplayItemsAndForeignEpisodesBeforeReadingDetails() {
        val replay = deliver()
        val visible = RevealedWorld(replay, replay.seq)
        val row = replay.threads.getValue(thread).items[4]
        val foreign = MediaItemKey(replay.episode.copy(episode = 99), thread, row)
        val elsewhere = MediaItemKey(replay.episode, ThreadId("elsewhere"), row)
        for (target in listOf(key(2), key(4), foreign, elsewhere)) {
            assertNull(query.revealedItem(visible, target) { error("Stale metadata") })
        }
        val current = MediaItemKey(replay.episode, thread, row)
        assertEquals("Location West", query.revealedItem(visible, current)?.text)
        val album = query.revealedItem(RevealedWorld(world, key(0).seq), key(0))
        assertEquals("2 photos — Map", album?.threadPreview()?.text)
    }

    @Test
    fun aLaterVisibleRowDoesNotAuthorizeEarlierItemsOrAnotherEpisode() {
        val place = key(4)
        val wrongEpisode = MediaItemKey(world.episode.copy(episode = 99), thread, items[4])
        val wrongTitle = MediaItemKey(world.episode.copy(title = TitleId("another")), thread, items[4])
        val wrongThread = MediaItemKey(world.episode, ThreadId("elsewhere"), items[4])
        val gap = MediaItemKey(world.episode, thread, world.timelines.getValue(OpContext.InScene).last())
        assertTrue(gap.seq < key(1).seq)
        val visible = setOf(wrongEpisode, wrongTitle, wrongThread, gap, key(5))
        for (target in listOf(place, wrongEpisode, wrongTitle, wrongThread, gap)) {
            assertNull(query.revealedItem(world, target, visible) { error("Out-of-scope metadata") })
        }
    }

    @Test
    fun rewindingCannotRevealANewBubbleOrPillWithMatchingFields() {
        val replay = deliver()
        val replayed = replay.threads.getValue(thread).items
        for (index in listOf(2, 4)) {
            assertEquals(items[index], replayed[index])
            val old = key(index)
            val fresh = MediaItemKey(replay.episode, thread, replayed[index])
            assertNotEquals(old, fresh)
            for (request in listOf(old, fresh)) {
                assertNull(query.revealedItem(replay, request, setOf(old)) { error("Stale lookup") })
            }
            assertNotNull(query.revealedItem(replay, fresh, setOf(fresh)))
        }
    }

    @Test
    fun deliveredBubblesAndPillsKeepTheSameGlyphAndCaptionAcrossSurfaces() {
        val expected =
            listOf(
                MediaPreview("photo", "2 photos — Map"),
                MediaPreview("voice", "Voice note 0:38"),
                MediaPreview("ride", "Ride · Waiting"),
                MediaPreview("attachment", "Attachment"),
            )
        val visible = expected.indices.map(::key).toSet()
        for ((index, preview) in expected.withIndex()) {
            val actual = checkNotNull(query.revealedItem(world, key(index), visible) { error("Unexpected binding") })
            assertEquals(preview, actual)
            val row = actual.threadPreview()
            assertEquals(preview.glyph, row.glyph)
            assertEquals(preview.text, row.text)
        }
    }

    @Test
    fun lazyDetailsReceiveOnlyTheExactVisibleAddress() {
        val place = key(4)
        val forward = key(5)
        val visible = setOf(place, forward, key(6), key(7))
        val lookups = mutableListOf<MediaItemKey>()

        fun resolve(target: MediaItemKey): MediaDetails {
            lookups.add(target)
            return when (target) {
                place -> MediaDetails(place = "Square")
                forward -> MediaDetails(forwardCount = 7)
                else -> error("Unexpected lookup")
            }
        }
        assertEquals("Location Square — West", query.revealedItem(world, place, visible, ::resolve)?.text)
        assertEquals("7 forwarded messages", query.revealedItem(world, forward, visible, ::resolve)?.text)
        assertNull(query.revealedItem(world, key(6), visible, ::resolve))
        assertNull(query.revealedItem(world, key(7), visible, ::resolve))
        assertEquals(listOf(place, forward), lookups)
    }

    @Test
    fun referenceEpisodeDeliveryRemainsPrivateUntilTheExactReveal() {
        val (title, pack) = sample(referenceId, 1)
        val step = playFirstRight(pack, World.start(title, pack))
        assertTrue(step.block == Block.Ended)
        var count = 0
        for ((id, state) in step.world.threads) {
            for (item in state.items) {
                if (item !is Item.Bubble || item.body is Body.Text) continue
                val key = MediaItemKey(step.world.episode, id, item)
                assertTrue(query.revealedItem(step.world, key, emptySet()) { error("Hidden metadata") } == null)
                val preview = query.revealedItem(step.world, key, setOf(key))
                assertTrue(preview != null && preview.glyph.isNotBlank())
                count++
            }
        }
        assertTrue(count > 0, "No reference media deliveries")
    }

    private fun key(index: Int) = MediaItemKey(world.episode, thread, items[index])

    private fun deliver(): World {
        val enter = Op.Enter(OpContext.InThread(thread))
        val image = Body.Media("photo", assets = listOf(AssetId("one"), AssetId("two")), caption = "Map")
        val ops =
            listOf(
                Op.Narrate(listOf("Start")),
                enter,
                Op.Say(sender, image),
                Op.Enter(OpContext.InScene),
                Op.Narrate(listOf("Elsewhere")),
                enter,
                Op.Say(sender, Body.Media("voice", seconds = 38, transcript = "Off screen")),
                Op.Sys(SysEvent("ride.update", mapOf("status" to "Waiting"))),
                Op.Say(sender, Body.Media("future", caption = "Unsupported")),
                Op.Say(sender, Body.Media("location.pin", caption = "West")),
                Op.Say(sender, Body.Forward("Items")),
                Op.Say(sender, Body.Text("Text only")),
                Op.Narrate(listOf("No preview")),
                Op.Lock("Stop", true),
            )
        val step = CheckedVm.run(EpisodePack(fixture.second.header, ops), start)
        assertTrue(step.block == Block.Ended)
        return step.world
    }
}
