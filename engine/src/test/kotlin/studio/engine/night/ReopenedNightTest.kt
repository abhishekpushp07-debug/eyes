package studio.engine.night

import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.persistentSetOf
import studio.engine.MemoryFileSpace
import studio.engine.SamplePacks
import studio.engine.SaveRig
import studio.engine.director.Pace
import studio.engine.query.Timelines
import studio.engine.save.AtomicStore
import studio.engine.session.Intent
import studio.engine.session.TitleSession
import studio.engine.vm.Input
import studio.engine.world.Item
import studio.script.model.ir.Body
import studio.script.model.ir.OpContext
import kotlin.test.Test
import kotlin.test.assertEquals

/** He lays the night, closes the phone and opens it again. The line lies there as he left it. */
internal class ReopenedNightTest {
    @Test
    fun theLineOfAReopenedPhoneIsTheSame() {
        val pack = nightPack()
        val title = nightTitle()
        val source = SamplePacks { _, _ -> title to pack }
        SaveRig(AtomicStore(MemoryFileSpace()), title.manifest.id, source).use { rig ->
            fun TitleSession.act(vararg intents: Intent) =
                intents.forEach { intent(it).also { rig.time.advance(AN_HOUR) } }
            val session = rig.open()
            val chat = Intent.Focus(OpContext.InThread(NEIGHBOUR))
            session.act(
                Intent.SetPace(Pace.INSTANT),
                Intent.Unlock(),
                chat,
                Intent.Focus(OpContext.InThread(HIDDEN)),
                chat,
            )
            session.act(Intent.Play(Input.Choose(FIRST, FIRST)))
            for (words in listOf(SEEN, "home")) session.act(Intent.Play(Input.SavePin(NEIGHBOUR, session.row(words))))
            val before = session.line()
            assertEquals(listOf("A torn ticket", SEEN, "home"), before.first)
            session.act(Intent.LeaveNight(session.state.value.playback, hand))
            session.act(
                Intent.LeaveNight(
                    session.state.value.playback
                        .inc(),
                    hand.copy(silent = false),
                ),
            )
            rig.close(session)
            val again = rig.open()
            rig.time.advance(AN_HOUR)
            assertEquals(before, again.line())
            assertEquals(hand, again.state.value.viewState.player.night, "his hand lies on it as he left it")
            rig.close(again)
        }
    }

    /** All that the tool draws: words, lanes, clocks, silences and contradictions. */
    private fun TitleSession.line(): Pair<List<String>, List<Any?>> {
        val board = checkNotNull(Timelines.of(nightPack())).board(this, state.value)
        val turned = setOf(BOOK)
        val drawn = listOf(board.lanes, board.clocks, board.facts(turned), board.gaps(turned), board.clashes(turned))
        return board.entries.map { it.text } to drawn.map { it.toList() }
    }

    private fun TitleSession.row(words: String): Int =
        state.value.view
            .items(OpContext.InThread(NEIGHBOUR))
            .first { ((it as? Item.Bubble)?.body as? Body.Text)?.text == words }
            .seq

    /** The clock is put right, the second thread hangs in front, and he holds a bare stretch. */
    private val hand =
        Timelines.Hand(
            AN_EVENING,
            CLOSE,
            persistentSetOf(BOOK),
            persistentListOf("two", "one"),
            persistentListOf(FIRST, FIRST.dec()),
            silent = true,
            asList = false,
        )

    private companion object {
        const val AN_EVENING = 30_000_000.5
        const val CLOSE = 2.5

        /** Long enough for every row of the evening. */
        const val AN_HOUR = 3_600_000L
    }
}
