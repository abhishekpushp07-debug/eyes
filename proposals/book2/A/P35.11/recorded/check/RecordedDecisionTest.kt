package studio.engine

import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toPersistentList
import org.junit.Assert.*
import org.junit.Test
import studio.engine.query.*
import studio.engine.session.SeasonFlow.Checkpoint
import studio.engine.session.SeasonFlow.Stored
import studio.engine.vm.Input
import studio.engine.vm.Journal
import studio.engine.world.*
import studio.kernel.*
import studio.script.model.ir.*
import studio.script.model.pack.Manifest
import studio.script.model.pack.TitlePack

internal class RecordedDecisionTest {
    private val key = EpisodeKey(TitleId("sample"), SeasonId("s"), 1)
    private val title = TitlePack(Manifest(key.title))
    private val header = PackHeader(key.title, key.season, 1)
    private val roster = SeasonRoster(emptySet(), emptyMap(), emptySet())
    private val facts = checkNotNull(SeasonFacts.start(roster).getOrNull())
    private val tick = StoryInstant(7)
    private val questions = listOf("a", "b", "c").map {
        InteractionDef(
            Presentation.REPLY, null, Resolution.COMMIT, it, null,
            listOf(OptionDef(" $it ", say = "spoken", result = ChoiceResult.WRONG), OptionDef("other")),
        )
    }
    private val pack = EpisodePack(header, questions)
    private val words = Lexicon(mapOf("decision.timeout" to "elapsed"))
    private val inputs = listOf(Input.Choose(0, 0), Input.Timeout(1), Input.Timeout(2))
    private val saved = listOf(0, -8, 1, -8, 2)
    private var calls = 0
    private var withdraw = false
    private fun view(
        codes: List<Int> = saved,
        observed: List<Input>? = null,
        edition: EpisodePack = pack,
        source: TitlePack = title,
        shown: List<InteractionDef> = questions,
        expected: List<Input> = inputs,
    ): List<Decision> {
        val attempts = questions.indices.map { index ->
            val skipped = index == 2
            val state = if (skipped) AttemptState.TIMED_OUT else AttemptState.RESOLVED
            InteractionRecord(
                index, Presentation.REPLY, state, if (skipped) 0 else 1, if (skipped) null else 0,
                persistentListOf(), 0,
            )
        }.toPersistentList()
        val result = EpisodeResult(Carry(), Stats(), attempts, replay = Replay(31L, codes.toPersistentList()))
        val stored = Stored(key, result, facts)
        val checkpoint = Checkpoint(1, 1, null, listOf(stored))
        var selected: Checkpoint? = checkpoint
        return DecisionTransition(checkpoint, roster, { selected }) { row, opening ->
            assertEquals(key, opening.key)
            row.recordedEvidence(source, edition) { decoded ->
                calls++
                assertEquals(expected, decoded.inputs)
                if (withdraw) selected = null
                val journal = observed?.let { Journal(it.toPersistentList()) } ?: decoded
                val route = DecisionReplay(
                    row, key, codes.size, true, attempts, journal, journal.inputs.map { tick }, shown,
                    setOf(0, 1, 2), words, mapOf(0 to 0, 1 to 0, 2 to null),
                )
                DecisionTransition.Evidence(checkpoint, route, emptyList(), emptySet())
            }
        }.decisions(key)
    }

    @Test fun physicalZeroMarkedZeroAndLegacySkipHaveDistinctInputs() {
        val rows = view()
        assertEquals(listOf(
            Decision("a", " a ", tick, false),
            Decision("b", "elapsed", tick, true),
            Decision("c", "elapsed", tick, true),
        ), rows)
        assertEquals(1, calls)
        for (row in rows) {
            assertTrue(row.javaClass.declaredFields.all { it.type.isPrimitive || it.type == String::class.java })
        }
    }

    @Test fun equalLengthAndEqualSettlementsCannotSwapTheTimedQuestion() {
        assertTrue(view(observed = listOf(Input.Timeout(0), Input.Choose(1, 0), Input.Timeout(2))).isEmpty())
        assertEquals(1, calls)
    }

    @Test fun reverseOrderUsesPackWideOptionNumbersAndJournalOrder() {
        val order = listOf(Input.Choose(1, 0), Input.Timeout(0), Input.Timeout(2))
        val rows = view(listOf(2, -8, 0, -8, 2), expected = order)
        assertEquals(listOf("b", "a", "c"), rows.map { it.prompt })
        assertEquals(listOf(" b ", "elapsed", "elapsed"), rows.map { it.chosen })
    }

    @Test fun aTimeoutTagInsideFillIsDataAndAnOmittedFillInvalidatesTheWholePage() {
        val codes = listOf(-10, 7, 2, -8, 0) + saved
        val order = listOf(Input.Fill(7, listOf(-8, 0))) + inputs
        assertEquals(3, view(codes, expected = order).size)
        assertTrue(view(codes, observed = inputs, expected = order).isEmpty())
    }

    @Test fun malformedSuffixNeverReachesTheObserverOrShowsThePrefix() {
        for (tail in listOf(listOf(-8), listOf(-10, 0, -1), listOf(-12), listOf(6), listOf(-4, 0))) {
            assertTrue(view(saved + tail).isEmpty())
        }
        assertEquals(0, calls)
    }

    @Test fun wrongPackAndTitleStopBeforeReplay() {
        val other = TitleId("else")
        assertTrue(view(source = TitlePack(Manifest(other))).isEmpty())
        for (h in listOf(header.copy(title = other), header.copy(season = SeasonId("s2")), header.copy(episode = 2))) {
            assertTrue(view(edition = EpisodePack(h, questions)).isEmpty())
        }
        assertEquals(0, calls)
    }

    @Test fun correctJournalCannotSubstituteDifferentDisplayedOptions() {
        assertTrue(view(shown = questions.reversed()).isEmpty())
        assertEquals(1, calls)
    }

    @Test fun withdrawalInsideReplaySuppressesAllRows() {
        withdraw = true
        assertTrue(view().isEmpty())
        assertEquals(1, calls)
    }
}
