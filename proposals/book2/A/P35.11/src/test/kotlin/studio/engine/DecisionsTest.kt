package studio.engine

import java.lang.reflect.ParameterizedType
import java.lang.reflect.Type
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toPersistentList
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import studio.engine.query.Decision
import studio.engine.query.DecisionReplay
import studio.engine.query.decisions
import studio.engine.session.SeasonFlow
import studio.engine.vm.Input
import studio.engine.vm.Journal
import studio.engine.world.AttemptState
import studio.engine.world.Carry
import studio.engine.world.EpisodeKey
import studio.engine.world.EpisodeResult
import studio.engine.world.InteractionRecord
import studio.engine.world.Replay
import studio.engine.world.SeasonFacts
import studio.engine.world.SeasonRoster
import studio.engine.world.Stats
import studio.kernel.Lexicon
import studio.kernel.PinId
import studio.kernel.SeasonId
import studio.kernel.StoryInstant
import studio.kernel.TitleId
import studio.script.model.ir.ChoiceResult
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.OptionDef
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution

class DecisionsTest {
    private val key = EpisodeKey(TitleId("test"), SeasonId("s"), 4)
    private val facts = checkNotNull(SeasonFacts.start(SeasonRoster(emptySet(), emptyMap(), emptySet())).getOrNull())
    private val moment = StoryInstant(0)
    private val timeout = Lexicon(mapOf("decision.timeout" to "τ"))

    private fun question(
        label: String,
        mode: Resolution = Resolution.COMMIT,
        present: Presentation = Presentation.REPLY,
    ) = InteractionDef(
        present, null, mode, label, null,
        listOf(OptionDef("first", result = ChoiceResult.WRONG), OptionDef(" $label ✓ ", say = "spoken")),
    )

    private fun record(
        index: Int,
        settled: Int? = 1,
        state: AttemptState = AttemptState.RESOLVED,
        present: Presentation = Presentation.REPLY,
    ) = InteractionRecord(index, present, state, 1, settled, persistentListOf(), 0)

    private fun select(
        inputs: List<Input> = listOf(Input.Choose(0, 1)),
        questions: List<InteractionDef> = listOf(question("q")),
        records: List<InteractionRecord> = listOf(record(0)),
        listed: Set<Int> = questions.indices.toSet(),
        clocks: List<StoryInstant?> = inputs.map { moment },
        words: Lexicon = timeout,
        deadlines: Map<Int, Int?> = emptyMap(),
        consumed: Int? = null,
        ended: Boolean = true,
        observed: List<InteractionRecord> = records,
        pack: EpisodeKey = key,
        replaced: Boolean = false,
    ): List<Decision> {
        val codes = inputs.flatMap {
            when (it) {
                is Input.Choose -> listOf(2 * it.interaction + it.option)
                is Input.Timeout -> listOf(-8, it.interaction)
                is Input.PinIt -> listOf(-4, 0)
                else -> listOf(-1)
            }
        }
        val saved = EpisodeResult(
            Carry(), Stats(), records.toPersistentList(), replay = Replay(9L, codes.toPersistentList()),
        )
        val stored = (1..4).map { SeasonFlow.Stored(key.copy(episode = it), saved, facts) }
        val state = SeasonFlow.Checkpoint(1, 5, SeasonFlow.Active(key.copy(episode = 5), Journal()), stored)
        return state.decisions(key) { source ->
            assertTrue(source === stored.last())
            assertEquals(codes, source.result.replay.codes)
            DecisionReplay(
                if (replaced) source.copy() else source, pack, consumed ?: codes.size, ended, observed,
                Journal(inputs.toPersistentList()), clocks, questions, listed, words, deadlines,
            )
        }
    }

    @Test
    fun listedCommitsFollowReplayOrderIncludingTiedTimesAndOmitOtherRoads() {
        val questions = listOf(question("a"), question("b"), question("c"), question("d"))
        val inputs = listOf(
            Input.Choose(2, 1), Input.Send, Input.Choose(1, 1), Input.PinIt(PinId("p")), Input.Choose(0, 1),
        )
        val result = select(inputs, questions, (0..2).map { record(it) }, setOf(0, 2, 3))
        assertEquals(listOf(Decision("c", " c ✓ ", moment, false), Decision("a", " a ✓ ", moment, false)), result)
        assertThrows(UnsupportedOperationException::class.java) { (result as MutableList<*>).clear() }
    }

    @Test
    fun labelsPreserveDisplayedWordsEvenForWrongOptionAndNeverUseSpokenText() {
        val result = select(inputs = listOf(Input.Choose(0, 0)), records = listOf(record(0, 0)))
        assertEquals(Decision("q", "first", moment, false), result.single())
        assertEquals(" q ✓ ", select().single().chosen)
    }

    @Test
    fun retryProofToolActionPatienceAndOptionalAreNeverListed() {
        val questions = listOf(
            question("r", Resolution.RETRY), question("p", present = Presentation.PROOF),
            question("t", present = Presentation.TOOL), question("a", present = Presentation.ACTION),
            question("p", Resolution.PATIENCE), question("o", Resolution.OPTIONAL),
            question("c", present = Presentation.CARD),
        )
        val records = questions.mapIndexed { i, q -> record(i, present = q.present) }
        val result = select(questions.indices.map { Input.Choose(it, 1) }, questions, records)
        assertEquals(listOf(Decision("c", " c ✓ ", moment, false)), result)
    }

    @Test
    fun timeoutWithoutOptionUsesTheLexiconAtThePreInputClock() {
        val result = select(
            listOf(Input.Send, Input.Timeout(0)), listOf(question("d", present = Presentation.DIALOG)),
            listOf(record(0, null, AttemptState.TIMED_OUT, Presentation.DIALOG)), clocks = listOf(null, moment + 7L),
            deadlines = mapOf(0 to null),
        )
        assertEquals(listOf(Decision("d", "τ", moment + 7L, true)), result)
    }

    @Test
    fun autoSelectedOptionIsNeverReportedAsATap() {
        val deadlines = mapOf(0 to 1)
        val timed = select(inputs = listOf(Input.Timeout(0)), deadlines = deadlines).single()
        assertEquals(Decision("q", "τ", moment, true), timed)
        assertEquals(Decision("q", " q ✓ ", moment, false), select(deadlines = deadlines).single())
    }

    @Test
    fun timeoutRequiresAnActualDeadlineAndTheConfiguredOption() {
        for (deadlines in listOf(emptyMap(), mapOf(0 to null), mapOf(0 to 0), mapOf(1 to 1))) {
            assertTrue(select(listOf(Input.Timeout(0)), deadlines = deadlines).isEmpty())
        }
    }

    @Test
    fun missingTimeoutWordsAndImpossibleClosuresFailClosed() {
        for (words in listOf(Lexicon(emptyMap()), Lexicon(mapOf("decision.timeout" to " ")))) {
            assertTrue(select(listOf(Input.Timeout(0)), words = words, deadlines = mapOf(0 to 1)).isEmpty())
        }
        for (entry in listOf(record(0, 9), record(0, null), record(0, 1, AttemptState.TIMED_OUT))) {
            val result = select(listOf(Input.Timeout(0)), records = listOf(entry), deadlines = mapOf(0 to entry.settled))
            assertTrue(result.isEmpty())
        }
    }

    @Test
    fun unfinishedAndForeignKeysDoNotStartReplay() {
        val state = SeasonFlow.Checkpoint(1, 2, SeasonFlow.Active(key, Journal()), emptyList())
        for (number in listOf(Int.MIN_VALUE, 0, 4, 5, Int.MAX_VALUE)) {
            assertTrue(state.decisions(key.copy(episode = number)) { error("unexpected replay") }.isEmpty())
        }
        assertTrue(select(pack = key.copy(title = TitleId("other"))).isEmpty())
        assertTrue(select(pack = key.copy(season = SeasonId("other"))).isEmpty())
        assertTrue(select(pack = key.copy(episode = 3)).isEmpty())
        assertTrue(select(replaced = true).isEmpty())
    }

    @Test
    fun incompleteReplaysAndAttemptDriftCannotReturnAPrefix() {
        assertTrue(select(ended = false).isEmpty())
        assertTrue(select(consumed = 0).isEmpty())
        assertTrue(select(consumed = 2).isEmpty())
        assertTrue(select(observed = listOf(record(0).copy(hints = 1))).isEmpty())
        val records = listOf(record(0), record(1))
        val questions = listOf(question("a"), question("b"))
        assertTrue(select(questions = questions, records = records).isEmpty())
        assertTrue(select(listOf(Input.Choose(0, 1), Input.Choose(1, 0)), questions, records).isEmpty())
    }

    @Test
    fun duplicateIndexesRepeatedCommitAndMalformedSelectionsAreRejected() {
        assertTrue(select(records = listOf(record(0), record(0))).isEmpty())
        assertTrue(select(inputs = List(2) { Input.Choose(0, 1) }).isEmpty())
        assertTrue(select(inputs = listOf(Input.Choose(7, 1))).isEmpty())
        assertTrue(select(inputs = listOf(Input.Choose(0, -1)), records = listOf(record(0, -1))).isEmpty())
        assertTrue(select(records = listOf(record(0, present = Presentation.TOOL))).isEmpty())
        assertTrue(select(records = listOf(record(0, state = AttemptState.OPEN))).isEmpty())
    }

    @Test
    fun missingOrMisalignedTimesAndEmptyPromptsYieldNoRows() {
        assertTrue(select(clocks = listOf(null)).isEmpty())
        assertTrue(select(clocks = emptyList()).isEmpty())
        assertTrue(select(clocks = listOf(moment, moment)).isEmpty())
        assertTrue(select(questions = listOf(question(" "))).isEmpty())
        val result = select(
            listOf(Input.Choose(0, 1), Input.Choose(1, 1)), listOf(question("a"), question("b")),
            listOf(record(0), record(1)), clocks = listOf(moment + 1L, moment),
        )
        assertTrue(result.isEmpty())
    }

    @Test
    fun reflectionFromSelectorFindsOnlyDecisionScalars() {
        val selector = Class.forName("studio.engine.query.DecisionsKt").declaredMethods.single { it.name == "decisions" }
        val seen = mutableSetOf<Type>()
        fun visit(type: Type) {
            if (!seen.add(type)) return
            when (type) {
                String::class.java, Long::class.java, Boolean::class.java, Int::class.java -> return
                is ParameterizedType -> {
                    assertEquals(List::class.java, type.rawType)
                    assertEquals(Decision::class.java, type.actualTypeArguments.single())
                    visit(type.actualTypeArguments.single())
                }
                else -> {
                    assertEquals(Decision::class.java, type)
                    val fields = Decision::class.java.declaredFields
                    assertEquals(setOf("prompt", "chosen", "at", "byTimeout"), fields.map { it.name }.toSet())
                    fields.forEach { visit(it.genericType) }
                    Decision::class.java.declaredMethods.forEach { visit(it.genericReturnType) }
                }
            }
        }
        visit(selector.genericReturnType)
        assertTrue(Decision::class.java in seen)
    }
}
