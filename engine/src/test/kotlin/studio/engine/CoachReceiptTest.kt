package studio.engine

import kotlinx.collections.immutable.persistentListOf
import kotlinx.serialization.json.Json
import studio.engine.director.DirectorState
import studio.engine.director.RevealedWorld
import studio.engine.session.Intent
import studio.engine.session.SessionState
import studio.engine.session.SessionStatus
import studio.engine.session.ViewState
import studio.engine.session.advance
import studio.engine.session.withCoachSeen
import studio.engine.vm.Vm
import studio.engine.world.World
import studio.kernel.ThreadId
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.OptionDef
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertSame

internal class CoachReceiptTest {
    @Test
    fun oldSavesDecodeAndEmptyReceiptsDoNotChangeExistingDefaultBytes() {
        val json = Json { encodeDefaults = true }
        val original = json.decodeFromString(ViewState.serializer(), "{}")
        assertEquals(ViewState(), original)
        assertFalse("coached" in json.encodeToString(ViewState.serializer(), original))
        val after = original.copy(player = ViewState.Player(coached = persistentListOf(KIND)))
        val encoded = json.encodeToString(ViewState.serializer(), after)
        assertEquals(after, json.decodeFromString(ViewState.serializer(), encoded))
    }

    @Test
    fun onlyTheCurrentVisibleToolCanExtendTheLatestView() {
        val (title, episode) = sample()
        val prompt =
            InteractionDef(Presentation.TOOL, KIND, Resolution.COMMIT, "Look", null, listOf(OptionDef("A")))
        val pack = EpisodePack(episode.header, listOf(Op.Ask(INDEX), Op.Lock("End", true)), listOf(prompt))
        val world = Vm.run(pack, World.start(title, pack)).world
        val screen = DirectorState(revealed = world.seq, locked = false)
        val next = ViewState(route = "files", searches = persistentListOf("ledger")).markRead(ThreadId("desk"), READ)
        val state =
            SessionState(
                RevealedWorld(world, world.seq, pack),
                screen,
                SessionStatus.PLAYING,
                viewState = next,
                playback = PLAYBACK,
            )
        val receipt = Intent.CoachSeen(PLAYBACK, INDEX, KIND)
        assertSame(next, state.withCoachSeen(receipt.copy(playback = PLAYBACK.dec())))
        assertSame(next, state.withCoachSeen(receipt.copy(kind = "search")))
        assertSame(next, state.withCoachSeen(receipt.copy(interaction = INDEX.inc())))
        assertSame(next, state.copy(director = screen.copy(locked = true)).withCoachSeen(receipt))
        val updated = state.withCoachSeen(receipt)
        assertEquals(next.copy(player = ViewState.Player(coached = persistentListOf(KIND))), updated)
        val marked = state.copy(viewState = updated)
        assertSame(updated, marked.withCoachSeen(receipt))
        val start = RevealedWorld(world, screen.revealed, pack)
        val restarted = marked.advance(screen, start, restart = true, accepted = false)
        assertEquals(ViewState(player = ViewState.Player(coached = persistentListOf(KIND))), restarted.viewState)
        assertSame(restarted.viewState, restarted.withCoachSeen(receipt))
    }

    private companion object {
        const val INDEX = 0
        const val KIND = "compare"
        const val PLAYBACK = 2L
        const val READ = 5
    }
}
