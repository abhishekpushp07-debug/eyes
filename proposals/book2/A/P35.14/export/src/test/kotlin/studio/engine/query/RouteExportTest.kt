package studio.engine.query

import java.nio.file.Files
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toPersistentList
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.assertThrows
import org.junit.Test
import studio.buildcheck.auditRouteClasses
import studio.engine.query.RouteReport.*
import studio.engine.session.SeasonFlow
import studio.engine.vm.Input as Event
import studio.engine.vm.Journal
import studio.engine.world.*
import studio.kernel.Lexicon
import studio.kernel.SeasonId
import studio.kernel.StoryInstant
import studio.kernel.TitleId
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.OptionDef
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution

class RouteExportTest {
    private val key = Key("t", "edition", 1, 3)
    private val season = SeasonId("season")
    private val episode = EpisodeKey(TitleId("t"), season, 1)
    private val facts = checkNotNull(SeasonFacts.start(SeasonRoster(emptySet(), emptyMap(), emptySet())).getOrNull())
    private val pack = Pack(
        key, "b", mapOf(
            "b" to Choice(listOf(Option(2, "hit", set = setOf("f")), Option(3, "a", set = setOf("f")))),
            "hit" to Block(4, "f", true, "a", "end"),
            "a" to Choice(listOf(Option(5, "end")), Marked(0)),
            "end" to End,
        ),
    )
    private val ledger = Ledger(
        listOf(key), listOf(Read(1, "hit", 4, "f", true)),
        listOf(Write(1, "b", 0, 2, "f", true), Write(1, "b", 1, 3, "f", true)),
    )
    private val end = State(flags = setOf("f"))
    private val picks = listOf(Input("b", 0), Input("a", null))
    private val save = MiniExport("t", "edition", true, listOf(Finished(1, 3, picks, end)))
    private val records = (0..1).map {
        InteractionRecord(it, Presentation.REPLY, AttemptState.RESOLVED, 1, 0, persistentListOf(), 0)
    }
    private val journal = listOf(Event.Choose(1, 0), Event.Send, Event.Timeout(0))

    private fun render(
        codes: List<Int> = listOf(1, -1, -8, 0),
        attempts: List<InteractionRecord> = records,
        file: MiniExport = save,
        ids: List<String> = listOf("a", "b"),
        words: String = "elapsed",
        replaced: Boolean = false,
        unknown: Boolean = false,
        retired: Boolean = false,
        ended: Boolean = true,
        clocks: List<StoryInstant?> = journal.map { StoryInstant(0) },
        projection: State = end,
        deadlines: Map<Int, Int?> = mapOf(0 to 0),
        listed: Set<Int> = setOf(0, 1),
    ): String {
        val result = EpisodeResult(
            Carry(), Stats(), attempts.toPersistentList(), replay = Replay(6, codes.toPersistentList()),
        )
        val stored = SeasonFlow.Stored(episode, result, facts)
        val state = SeasonFlow.Checkpoint(9, 2, null, listOf(stored))
        val questions = (1..2).map {
            InteractionDef(Presentation.REPLY, null, Resolution.COMMIT, "prompt", null, List(it) { OptionDef("word") })
        }
        var live = if (unknown) null else state
        return state.routeExport(season, listOf(pack), ledger, listOf(ids), file, { live }) { k, source, prior ->
            assertEquals(key, k)
            assertTrue(source === stored && prior == null && source.result.replay.seed == 6L)
            if (retired) live = null
            DecisionReplay(
                if (replaced) source.copy() else source, episode, codes.size, ended, attempts,
                Journal(journal.toPersistentList()), clocks, questions, listed, Lexicon(mapOf("decision.timeout" to words)),
                deadlines,
            ) to projection
        }
    }

    private fun refused(block: () -> Unit) {
        assertThrows(IllegalArgumentException::class.java) { block() }
    }

    @Test fun journalOrderAndTimeoutSurviveWithoutLeakingDecisionWords() {
        val text = render()
        assertTrue("branch hit line 4" in text && "flags f" in text && "timeouts 2:a:marked[0]" in text)
        assertTrue(listOf("word", "prompt", "elapsed").none { it in text })
    }

    @Test fun sameEndAndSameAutoOptionDoNotProveTheChosenRoad() {
        for (wrong in listOf(picks.first().copy(index = 1), picks.last().copy(index = 0))) {
            val edited = picks.map { if (it.choice == wrong.choice) wrong else it }
            refused { render(file = save.copy(finished = listOf(save.finished.single().copy(inputs = edited)))) }
        }
    }

    @Test fun equalLengthSubstitutionMissingSendAndTailAreRejected() {
        for (codes in listOf(listOf(2, -1, -8, 0), listOf(1, -8, 0), listOf(1, -1, -8, 0, -1), listOf(1, -1, -8))) {
            refused { render(codes = codes) }
        }
    }

    @Test fun missingWordsWrongClocksAndSettledOptionFailTheActualSelector() {
        refused { render(words = " ") }
        refused { render(clocks = listOf(StoryInstant(1), null, StoryInstant(0))) }
        refused { render(attempts = listOf(records.first(), records.last().copy(settled = 1))) }
    }

    @Test fun emptyListedViewIsValidOnlyWhenNoListedDecisionIsMissing() {
        assertEquals(render(), render(listed = emptySet()))
        refused { render(attempts = emptyList()) }
        refused { render(attempts = records + records.first(), listed = emptySet()) }
    }

    @Test fun staleOrUnownedReplayNeverProducesAPrefix() {
        refused { render(unknown = true) }
        refused { render(retired = true) }
        refused { render(replaced = true) }
        refused { render(ended = false) }
        refused { render(projection = State()) }
    }

    @Test fun staleGraphDeadlineAndOptOutAreRejected() {
        refused { render(ids = listOf("b", "a")) }
        refused { render(ids = listOf("a", "a")) }
        refused { render(deadlines = mapOf(0 to null)) }
        refused { render(file = save.copy(internalOptIn = false)) }
    }

    @Test fun developerExportFacadeIsRejectedAsAReleaseInput() {
        val jar = Files.createTempFile("export", ".jar")
        try {
            ZipOutputStream(Files.newOutputStream(jar)).use { output ->
                output.putNextEntry(ZipEntry("studio/engine/query/RouteReportKt.class"))
                checkNotNull(javaClass.getResourceAsStream("RouteReportKt.class")).use { it.copyTo(output) }
            }
            val failure = assertThrows(IllegalArgumentException::class.java) { auditRouteClasses(listOf(jar)) }
            assertEquals("P35.14 developer class in release: studio/engine/query/RouteReport", failure.message)
        } finally {
            Files.deleteIfExists(jar)
        }
    }
}
