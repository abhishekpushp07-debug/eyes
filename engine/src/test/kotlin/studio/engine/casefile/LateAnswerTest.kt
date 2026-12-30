package studio.engine.casefile

import kotlinx.coroutines.runBlocking
import studio.engine.ending.Seasons
import studio.engine.firstRightInput
import studio.engine.query.CaseFile
import studio.engine.query.CaseFile.MomentKind
import studio.engine.save.SaveFile
import studio.engine.session.History
import studio.engine.vm.Block
import studio.engine.vm.Input
import studio.engine.vm.Journal
import studio.engine.vm.Vm
import studio.engine.world.Carry
import studio.engine.world.World
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

/** A question with a clock. He can take the option that silence takes, or let his time run out, and hears the same. */
internal class LateAnswerTest {
    private val seasons = Seasons("p70")
    private val pack = seasons.pack(FourDays.FIRST)
    private val question = pack.interactions.indexOfFirst { "Do you let her answer" in it.prompt }
    private val silence = pack.interactions[question].options.indexOfFirst { it.label == LABEL }

    @Test
    fun whatTheClockSaidForHimHeHasNotSaid() {
        for (file in files(Input.Choose(question, silence))) assertEquals(listOf(LABEL), file.said())
        for (file in files(Input.Timeout(question))) assertEquals(emptyList(), file.said())
    }

    /** What else he said that evening stays, for each of those he took himself. */
    @Test
    fun onlyThatOneIsMissing() {
        val (taken, late) = listOf(Input.Choose(question, silence), Input.Timeout(question)).map { files(it).last() }
        assertEquals(taken.decided() - LABEL, late.decided())
        assertEquals(taken.exhibits, late.exhibits)
        assertEquals(taken.proved, late.proved)
    }

    /** The file when the evening is over, and the one of the next morning, which comes from the save. */
    private fun files(own: Input): List<CaseFile> {
        val evening = evening(own)
        val start = SaveFile(seasons.title.manifest.id, seasons.title.manifest.version)
        val saved = with(seasons) { start.finish(FourDays.FIRST, SEED, evening.journal.inputs) }
        val history = History(seasons.title) { seasons.pack(it.episode) }
        val live = Season(listOf(evening), saved).book(evening.frame(), history)
        return listOf(live, runBlocking { history.book(evening.frame(), saved.season) }).map { it.caseFile() }
    }

    private fun evening(own: Input): Evening {
        val steps = mutableListOf(Vm.run(pack, World.start(seasons.title, pack, seed = SEED)))
        var journal = Journal()
        while (true) {
            val before = steps.last()
            val asked = (before.block as? Block.NeedsChoice)?.interaction == question
            val input = (if (asked) own else firstRightInput(pack, before)) ?: break
            val step = assertNotNull(Vm.apply(pack, before.world, input).getOrNull(), "$input")
            journal = journal.append(input, before.world, step)
            steps.add(step)
        }
        return Evening(pack, Carry(), SEED, steps, journal)
    }

    private fun CaseFile.decided(): List<String> =
        days.flatMap { it.moments }.filter { it.kind == MomentKind.DECIDED }.map { it.words }

    private fun CaseFile.said(): List<String> =
        (decided() + scenes.mapNotNull { it.answer?.said }).filter { it == LABEL }.distinct()

    private companion object {
        const val LABEL = "Let her answer"
        const val SEED = 0L
    }
}
