package studio.apps.chat

import kotlinx.collections.immutable.persistentSetOf
import studio.engine.vm.Vm
import studio.engine.world.Carry
import studio.engine.world.Inventory
import studio.engine.world.PlayerPin
import studio.engine.world.World
import studio.kernel.AppId
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

internal class SavedLineRouteTest {
    private val original = ArtworkEpisode()
    private val first =
        original.events
            .first()
            .item.seq
    private val thread = original.thread
    private val pin = PlayerPin(thread, first, original.start.episode.episode)
    private val origin = original.start.episode
    private val line = SavedLine(origin, pin)
    private val app = mapOf(thread to AppId("chat"))
    private val links = ChatLinks(app) { listOf(first.toLong()) }
    private val carry = Carry(inventory = Inventory(playerPins = persistentSetOf(pin)))

    private fun play(fixture: ArtworkEpisode): World {
        val start = World.start(fixture.titlePack, fixture.pack, carry)
        return Vm.run(fixture.pack, start).world
    }

    @Test
    fun aCarriedSequenceCannotSelectADifferentEpisode() {
        assertEquals(first.toLong(), links.savedLine(line, play(original))?.route?.at)
        val later = ArtworkEpisode(episode = origin.episode.inc())
        assertEquals(
            first,
            later.events
                .first()
                .item.seq,
        )
        assertNull(links.savedLine(line, play(later)))
    }

    @Test
    fun onlyAVisibleHeldBookmarkCanResolveAndItNeverFallsBackToANeighbour() {
        val before = World.start(original.titlePack, original.pack, carry)
        assertNull(links.savedLine(line, before))
        assertNull(links.savedLine(line, original.step.world))
        val other = ChatLinks(app) { listOf(first.toLong().inc()) }
        assertNull(other.savedLine(line, play(original)))
    }
}
