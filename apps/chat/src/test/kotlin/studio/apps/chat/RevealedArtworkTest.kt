package studio.apps.chat

import studio.apps.chat.media.ArtworkKey
import studio.apps.chat.media.RevealedArtwork
import studio.engine.director.RevealedWorld
import studio.engine.vm.Emit
import studio.kernel.ThreadId
import studio.script.model.ir.OpContext
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNotSame
import kotlin.test.assertNull

@Suppress("MagicNumber") // Exact fixture operations, episode numbers, page indices and dimensions.
class RevealedArtworkTest {
    private val fixture = ArtworkEpisode()
    private val events = fixture.events
    private val first = events.first()
    private val key = fixture.keys.first()
    private val origin = checkNotNull(first.mediaOrigin)

    @Test
    fun directorPrefixUnlocksOnlyTheEmittedPageAndNeverAContradictoryPc() {
        val world = fixture.step.world

        fun visibleThrough(seq: Int) = RevealedArtwork(fixture.pack, world, RevealedWorld(world, seq, fixture.pack))
        val visible = visibleThrough(first.item.seq)
        assertEquals(origin.operation, first.pc)
        assertNull(visibleThrough(first.item.seq.dec()).resolve(first, 0))
        assertEquals("wide", visible.resolve(first, 0)?.card?.assetId)
        assertNull(visible.resolve(first.copy(pc = events[1].pc), 0))
        assertNull(visible.resolve(first.copy(mediaOrigin = null), 0))
        assertNull(visible.resolve(events[1], 0))
        assertNull(visible.resolve(events.last(), 1))
        assertEquals("last", visibleThrough(world.seq).resolve(events.last(), 1)?.card?.assetId)
    }

    @Test
    fun aPriorDirectorPrefixCannotUnlockAReplayInEitherDirection() {
        val world = fixture.step.world
        val visible = RevealedWorld(world, world.seq, fixture.pack)
        val replay = fixture.run()
        val fresh = replay.emits.filterIsInstance<Emit.ItemAdded>().first()
        val stale = RevealedArtwork(fixture.pack, replay.world, visible)
        assertNull(stale.resolve(first, 0))
        assertNull(stale.resolve(fresh, 0))
        val current = RevealedWorld(replay.world, replay.world.seq, fixture.pack)
        val renewed = RevealedArtwork(fixture.pack, replay.world, current)
        assertEquals("wide", renewed.resolve(fresh, 0)?.card?.assetId)
        assertNull(renewed.resolve(first, 0))
    }

    @Test
    fun identicalPhotosAndSkippedInstructionsSelectTheirOwnSlots() {
        assertEquals(listOf(3, 4, 5), events.map { it.mediaOrigin?.operation })
        assertNotEquals(first.item.seq, origin.operation)
        val scope = fixture.scope()
        val wide = assertNotNull(scope.resolve(first, 0)).card
        val tall = assertNotNull(scope.resolve(events[1], 0)).card
        assertEquals("wide", wide.assetId)
        assertEquals("tall", tall.assetId)
        assertEquals(4f / 3f, wide.ratio)
        assertEquals(3f / 4f, tall.ratio)
        assertEquals("Artist", wide.sender)
        assertEquals("12:30", wide.time)
        assertNull(scope.resolve(first, 1))
    }

    @Test
    fun mixedAlbumRetainsLoadedPageAndRefusesIncompleteTables() {
        val scope = fixture.scope()
        val album = events.last()
        for (page in listOf(-1, 0, 2)) assertNull(scope.resolve(album, page))
        assertEquals("last", scope.resolve(album, 1)?.card?.assetId)
        val incomplete = ArtworkEpisode(omitLoadedPage = true)
        assertNull(incomplete.scope().resolve(incomplete.events.last(), 0))
    }

    @Test
    fun laterVisibleItemsDoNotRevealEarlierPhotosOrOtherThreads() {
        val elsewhere = ThreadId("elsewhere")
        val wrongKeys =
            setOf(
                fixture.keys.last(),
                ArtworkKey(key.episode.copy(episode = 2), key.thread, first.item),
                ArtworkKey(key.episode, elsewhere, first.item),
                fixture.keys[1],
            )
        assertNull(fixture.scope(wrongKeys).resolve(first, 0))
        assertNull(fixture.scope(snapshot = fixture.start).resolve(first, 0))
        val changed = first.copy(context = OpContext.InThread(elsewhere))
        assertNull(fixture.scope(wrongKeys).resolve(changed, 0))
        assertNull(fixture.scope().resolve(first.copy(context = OpContext.InScene), 0))
    }

    @Test
    fun anOldEmissionCannotAuthorizeAnIdenticalReplayOrAnotherEpisode() {
        val replay = fixture.run()
        val fresh = replay.emits.filterIsInstance<Emit.ItemAdded>().first()
        assertEquals(first.item, fresh.item)
        assertNotSame(first.item, fresh.item)
        val stale = fixture.scope(snapshot = replay.world)
        assertNull(stale.resolve(first, 0))
        assertNull(stale.resolve(fresh, 0))
        val renewed = ArtworkKey(replay.world.episode, fixture.thread, fresh.item)
        assertNotEquals(key, renewed)
        val scope = fixture.scope(setOf(renewed), replay.world)
        assertNull(scope.resolve(first, 0))
        assertEquals("wide", scope.resolve(fresh, 0)?.card?.assetId)
        val next = ArtworkEpisode(episode = 2)
        assertNull(fixture.scope(source = next.pack).resolve(first, 0))
        assertNull(next.scope().resolve(first, 0))
    }

    @Test
    fun anOriginCannotBeReassignedToAnotherOperationOrPack() {
        val scope = fixture.scope()
        val changed =
            listOf(
                null,
                origin.copy(contentHash = "wrong"),
                origin.copy(episode = origin.episode.copy(episode = 2)),
                origin.copy(operation = -1),
                origin.copy(operation = 1),
                origin.copy(operation = 2),
                origin.copy(operation = 4),
            )
        for (value in changed) assertNull(scope.resolve(first.copy(mediaOrigin = value), 0))
        val blank = fixture.pack.withContentHash("")
        val noHash = first.copy(mediaOrigin = origin.copy(contentHash = ""))
        assertNull(fixture.scope(source = blank).resolve(noHash, 0))
    }
}
