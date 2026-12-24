package studio.apps.chat

import kotlinx.collections.immutable.persistentSetOf
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.runBlocking
import studio.apps.chat.gesture.MessageTarget
import studio.engine.director.DirectorState
import studio.engine.director.RevealedWorld
import studio.engine.query.Selectors
import studio.engine.session.SessionState
import studio.engine.session.SessionStatus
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
    private val line = MessageTarget(thread, first.toLong())
    private val app = mapOf(thread to AppId("chat"))
    private val links = ChatLinks(app) { listOf(first.toLong()) }
    private val carry = Carry(inventory = Inventory(playerPins = persistentSetOf(pin)))

    private fun play(fixture: ArtworkEpisode): World {
        val start = World.start(fixture.titlePack, fixture.pack, carry)
        return Vm.run(fixture.pack, start).world
    }

    private fun select(
        world: World,
        source: ArtworkEpisode = original,
        revealed: Int = world.seq,
    ): Selectors {
        val view = RevealedWorld(world, revealed, source.pack)
        val state = SessionState(view, DirectorState(revealed = revealed), SessionStatus.PLAYING)
        return Selectors(MutableStateFlow(state))
    }

    @Test
    fun aCarriedSequenceCannotSelectADifferentEpisode() =
        runBlocking {
            assertEquals(first.toLong(), links.savedLine(line, select(play(original)))?.route?.at)
            val later = ArtworkEpisode(episode = origin.episode.inc())
            assertEquals(
                first,
                later.events
                    .first()
                    .item.seq,
            )
            assertNull(links.savedLine(line, select(play(later), later)))
        }

    @Test
    fun onlyAVisibleHeldBookmarkCanResolveAndItNeverFallsBackToANeighbour() =
        runBlocking {
            val before = World.start(original.titlePack, original.pack, carry)
            assertNull(links.savedLine(line, select(before)))
            assertNull(links.savedLine(line, select(original.step.world)))
            assertNull(links.savedLine(line, select(play(original), revealed = first.dec())))
            val other = ChatLinks(app) { listOf(first.toLong().inc()) }
            assertNull(other.savedLine(line, select(play(original))))
        }
}
