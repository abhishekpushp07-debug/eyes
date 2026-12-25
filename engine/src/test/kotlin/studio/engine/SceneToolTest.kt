package studio.engine

import org.junit.runner.RunWith
import org.junit.runners.Parameterized
import studio.engine.director.DirectorMode
import studio.engine.save.AtomicStore
import studio.engine.session.Intent
import studio.engine.session.SessionStatus
import studio.engine.session.TitleSession
import studio.engine.vm.Input
import studio.engine.world.Item
import studio.kernel.PlaceId
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.OptionDef
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
import studio.script.model.ir.Target
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

@RunWith(Parameterized::class)
internal class SceneToolTest(
    named: Boolean,
) {
    private val title = sample().first
    private val source = sample().second
    private val timing = title.manifest.pacing
    private val answer = Target.Text("match")
    private val option = OptionDef("Match", targets = listOf(answer))
    private val tool = InteractionDef(Presentation.TOOL, "search", Resolution.COMMIT, "Find", null, listOf(option))
    private val grant = Op.Grant(source.pins.first().id)
    private val rows = if (named) listOf(Op.Scene(PlaceId("station"), emptyList()), grant) else listOf(grant)
    private val chat =
        OpContext.InThread(
            title.cast.threads
                .first()
                .id,
        )

    private fun pack(before: List<Op>): EpisodePack {
        val ops = before + listOf(Op.Ask(INDEX), Op.Lock("End", true))
        return EpisodePack(source.header, ops, listOf(tool), pins = source.pins).withHashes()
    }

    @Test
    fun tapReleasesTheToolImmediately() {
        play { session ->
            session.intent(Intent.Hurry)
            time.advance(NOW)
            session
        }
    }

    @Test
    fun readingExpiresOnTimeAndTheToolStillWorksAfterAnIdleMinute() {
        play { session ->
            time.advance(timing.ceilMs.coerceAtLeast(MINIMUM).dec())
            assertNotNull(session.state.value.director.scene)
            time.advance(TICK)
            assertNull(session.state.value.director.scene)
            time.advance(MINUTE)
            session
        }
    }

    @Test
    fun reopeningDuringTheLastRowStillReleasesTheTool() {
        play { session ->
            close(session)
            val restored = open()
            assertNotNull(restored.state.value.director.scene)
            time.advanceUntilIdle()
            restored
        }
    }

    @Test
    fun aMissAfterLeavingTheSceneKeepsThePlayersChosenFocus() {
        play { session ->
            time.advanceUntilIdle()
            session.intent(Intent.Focus(chat))
            time.advance(NOW)
            submit(session, Target.Text("miss"))
            assertEquals(chat, session.state.value.director.focus)
            session
        }
    }

    @Test
    fun aQuestionInTheNextChatWaitsForThatChatToOpen() {
        (title to pack(rows + Op.Enter(chat))).sessionClock().use { time ->
            time.advanceUntilIdle()
            val screen = time.director.state.value.director
            assertEquals(DirectorMode.WAITING_FOCUS, screen.mode)
            assertNotNull(screen.scene)
            assertEquals(chat, screen.notices.single().context)
            time.perform(Intent.Focus(chat))
            assertNull(time.director.state.value.director.scene)
            assertEquals(chat, time.director.state.value.decisionContext)
        }
    }

    private fun play(proceed: SaveRig.(TitleSession) -> TitleSession) {
        val episode = pack(rows)
        val store = AtomicStore(MemoryFileSpace())
        SaveRig(store, source = SamplePacks { _, _ -> title to episode }).use { rig ->
            val first = rig.open()
            rig.time.advance(rows.size * timing.bubbleGapMs)
            val reading = first.state.value
            assertIs<Item.PinDrop>(reading.view.items(OpContext.InScene).last())
            assertNotNull(reading.director.scene)
            assertEquals(DirectorMode.REVEALING, reading.director.mode)
            val session = rig.proceed(first)
            val ready = session.state.value
            assertFalse(ready.director.locked)
            assertNull(ready.director.scene)
            assertEquals(DirectorMode.IDLE, ready.director.mode)
            assertEquals(OpContext.InScene, ready.decisionContext)
            rig.submit(session, answer)
            assertEquals(SessionStatus.EPISODE_ENDED, session.state.value.status)
            rig.close(session)
        }
    }

    private fun SaveRig.submit(
        session: TitleSession,
        target: Target,
    ) {
        var accepted = false
        session.playFrom(session.state.value, Input.Submit(INDEX, target)) { ok, _ -> accepted = ok }
        time.advanceUntilIdle()
        assertTrue(accepted)
    }

    companion object {
        private const val INDEX = 0
        private const val NOW = 0L
        private const val TICK = 1L
        private const val MINIMUM = 2_500L
        private const val MINUTE = 60_000L

        @JvmStatic
        @Parameterized.Parameters(name = "named={0}")
        fun scenes() = listOf(false, true)
    }
}
