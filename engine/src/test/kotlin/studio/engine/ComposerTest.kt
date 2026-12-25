package studio.engine

import studio.engine.director.RevealLoop
import studio.engine.director.autoSendMs
import studio.engine.director.composer
import studio.engine.vm.Block
import studio.engine.vm.Input
import studio.engine.world.World
import studio.script.model.ContactKind
import studio.script.model.LexKeys
import studio.script.model.ir.Body
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.testkit.VirtualDirector
import kotlin.math.ceil
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

internal class ComposerTest {
    private val fixture = sample()
    private val title = fixture.first
    private val player = title.cast.contacts.first { it.kind == ContactKind.ME }
    private val context =
        OpContext.InThread(
            title.cast.threads
                .first()
                .id,
        )
    private val text = "👩‍💻".repeat(COUNT)
    private val line = Op.Say(player.id, Body.Text(text))
    private val pack = EpisodePack(fixture.second.header, listOf(Op.Enter(context), line, Op.Lock("End", true)))
    private val step = CheckedVm.run(pack, World.start(title, pack))
    private val duration = ceil(COUNT * SECOND_MS / player.typing.cps).toLong()

    @Test
    fun fortyGraphemesBecomeReadyAtPlayerSpeed() {
        assertEquals(Block.NeedsSend, step.block)
        val composer = title.composer(context, line)
        assertEquals(COUNT, composer.count)
        assertEquals(duration, composer.durationMs)
        assertNull(composer.tap(composer.at(duration.dec()).typedGraphemes))
        assertEquals(Input.Send, composer.tap(composer.at(duration).typedGraphemes))
        loop().use { time ->
            time.director.onStep(step)
            time.advance(ZERO)
            assertNull(time.director.state.value.composing)
            time.director.focus(context)
            time.advance(duration.dec())
            assertNull(time.director.state.value.ready)
            time.advance(ONE)
            assertEquals(composer.ready, time.director.state.value.ready)
        }
    }

    @Test
    fun earlyTapCompletesAndSecondTapSends() {
        val sends = mutableListOf<Input>()
        loop(send = { sends.add(Input.Send) }).use { time ->
            time.director.focus(context)
            time.director.onStep(step)
            time.advance(ONE)
            time.director.tapSend()
            time.advance(ZERO)
            assertEquals(
                text,
                time.director.state.value.ready
                    ?.text,
            )
            assertTrue(sends.isEmpty())
            time.director.tapSend()
            time.advanceUntilIdle()
            assertEquals(listOf<Input>(Input.Send), sends)
        }
    }

    @Test
    fun automaticSendFiresExactlyOnceAtTheDeadline() {
        var sends = NONE
        loop(auto = true, send = { sends++ }).use { time ->
            time.director.focus(context)
            time.director.onStep(step)
            time.advance(duration + title.manifest.pacing.autoSendMs - ONE)
            assertEquals(NONE, sends)
            time.advance(ONE)
            assertEquals(NONE.inc(), sends)
            time.advanceUntilIdle()
            assertEquals(NONE.inc(), sends)
        }
    }

    @Test
    fun aForwardIsReadyInFullOnTheFirstFrameAndSendsOnTheFirstTap() {
        val body = Body.Forward("Rosters · Map")
        val forward = Op.Say(player.id, body)
        val episode = EpisodePack(fixture.second.header, listOf(Op.Enter(context), forward, Op.Lock("End", true)))
        val opening = CheckedVm.run(episode, World.start(title, episode))
        var sends = NONE
        loop(episode = episode, send = { sends++ }).use { time ->
            val director = time.director
            director.focus(context)
            director.onStep(opening)
            time.advance(ZERO)
            assertNull(director.state.value.composing)
            assertEquals(
                "↪  Forwarded ${body.what}",
                director.state.value.ready
                    ?.text,
            )
            director.tapSend()
            time.advance(ZERO)
            assertEquals(NONE.inc(), sends)
        }
        val localized = title.copy(lexicon = mapOf(LexKeys.MEDIA_FORWARD_LABEL to "↪ Enviado"))
        assertEquals("↪ Enviado ${body.what}", localized.composer(context, forward).ready.text)
    }

    private fun loop(
        episode: EpisodePack = pack,
        auto: Boolean = false,
        send: () -> Unit = {},
    ) = VirtualDirector(
        { scope, clock -> RevealLoop(scope, title, episode, clock, locked = false, autoSend = auto, send = send) },
        { it.state },
    )

    private companion object {
        const val COUNT = 40
        const val SECOND_MS = 1_000.0
        const val NONE = 0
        const val ZERO = 0L
        const val ONE = 1L
    }
}
