package studio.engine

import studio.engine.query.replyLine
import studio.engine.vm.Input
import studio.engine.world.Status
import studio.engine.world.World
import studio.script.model.ir.Body
import studio.script.model.ir.ChoiceResult
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.OptionDef
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

internal class ReplyLineTest {
    private val title = sample().first
    private val header = sample().second.header
    private val line = "Only these words"
    private val player = World.start(title, sample().second).player
    private val spoken =
        OptionDef(
            "Longer label",
            say = line,
            result = ChoiceResult.WRONG,
            outcome = listOf(Op.Say(player, Body.Text(line))),
        )

    private fun pack(type: Presentation): EpisodePack {
        val options = listOf(spoken, OptionDef("Silent action"))
        val ask = InteractionDef(type, null, Resolution.RETRY, "Choose", null, options)
        return EpisodePack(header, listOf(Op.Ask(FIRST), Op.Lock("Done", true)), listOf(ask))
    }

    @Test
    fun onlyAnOpenUntriedReplyCanSupplyAFlight() {
        val episode = pack(Presentation.REPLY)
        val start = World.start(title, episode)
        assertNull(start.replyLine(episode, FIRST, FIRST))
        val opened = CheckedVm.run(episode, start).world
        assertEquals(line, opened.replyLine(episode, FIRST, FIRST))
        assertNull(opened.replyLine(episode, FIRST, SECOND))
        assertNull(opened.replyLine(episode, FIRST, Int.MAX_VALUE))
        val retry = validStep(episode, opened, Input.Choose(FIRST, FIRST)).world
        assertNull(retry.replyLine(episode, FIRST, FIRST))
        val closed = validStep(episode, retry, Input.Choose(FIRST, SECOND)).world
        assertNull(closed.replyLine(episode, FIRST, FIRST))
    }

    @Test
    fun unrelatedPromptsAndInactiveWorldsCannotSupplyText() {
        val card = pack(Presentation.CARD)
        val world = CheckedVm.run(card, World.start(title, card)).world
        assertNull(world.replyLine(card, FIRST, FIRST))
        val episode = pack(Presentation.REPLY)
        val other = world.episode.copy(episode = world.episode.episode.inc())
        assertNull(world.copy(episode = other).replyLine(episode, FIRST, FIRST))
        assertNull(world.copy(status = Status.FAULTED).replyLine(episode, FIRST, FIRST))
    }

    private companion object {
        const val FIRST = 0
        const val SECOND = 1
    }
}
