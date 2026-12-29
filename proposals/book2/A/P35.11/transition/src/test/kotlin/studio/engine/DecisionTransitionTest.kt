package studio.engine

import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.persistentMapOf
import kotlinx.collections.immutable.persistentSetOf
import org.junit.Assert.*
import org.junit.Test
import studio.engine.query.Decision
import studio.engine.query.DecisionReplay
import studio.engine.query.DecisionTransition
import studio.engine.query.DecisionTransition.Evidence
import studio.engine.session.Next
import studio.engine.session.SeasonBoundary
import studio.engine.session.SeasonFlow
import studio.engine.session.SeasonFlow.Checkpoint
import studio.engine.session.SeasonFlow.Stored
import studio.engine.vm.Input
import studio.engine.vm.Journal
import studio.engine.world.*
import studio.kernel.*
import studio.script.model.ir.*

internal class DecisionTransitionTest {
    private val key = EpisodeKey(TitleId("sample"), SeasonId("s"), 2)
    private val first = key.copy(episode = 1)
    private val person = ContactId("person")
    private val group = ThreadId("group")
    private val roster = SeasonRoster(setOf(person), mapOf(group to listOf(person)), setOf(group))
    private val facts = checkNotNull(SeasonFacts.start(roster).getOrNull())
    private val prior = Carry(flags = persistentSetOf(FlagId("ONLY_PRIOR")), patience = persistentMapOf(person to 1))
    private val previous = Stored(first, EpisodeResult(prior, Stats()), facts)
    private val history = listOf(
        SeasonRow(1, group, SeasonChange.Removed(person)),
        SeasonRow(2, group, SeasonChange.Named(person, "hidden")),
    )
    private val record = InteractionRecord(0, Presentation.REPLY, AttemptState.RESOLVED, 1, 1, persistentListOf(), 0)
    private val result = EpisodeResult(
        Carry(), Stats(), persistentListOf(record, record.copy(index = 1)),
        replay = Replay(57L, persistentListOf(3, -8, 0)),
    )
    private val initial = Checkpoint(9, 1, SeasonFlow.Active(key, Journal()), listOf(previous))
    private val done = run {
        var written: Checkpoint? = null
        val boundary = SeasonBoundary(initial, 2, roster, { error("pack") }, { error("start") }) { old, new ->
            assertSame(initial, old)
            written = new
        }
        checkNotNull(boundary.finish(initial, key, result, history, setOf(1)).getOrNull())
        checkNotNull(written).also { assertSame(it, boundary.checkpoint) }
    }
    private var selected: Checkpoint? = done
    private val clock = StoryInstant(4)
    private val questions = listOf("b", "a").map {
        InteractionDef(
            Presentation.REPLY, null, Resolution.COMMIT, it, null,
            listOf(OptionDef("unselected"), OptionDef(" $it ", say = "spoken", flags = listOf(FlagId("HIDDEN")))),
        )
    }
    private var words = Lexicon(mapOf("decision.timeout" to "τ"))
    private var reads = 0

    private fun evidence(stored: Stored, opening: Next.Episode): Evidence {
        reads++
        assertSame(done.results[1], stored)
        assertEquals(57L, stored.result.replay.seed)
        assertEquals(Next.Episode(key, prior.copy(patience = persistentMapOf()), facts), opening)
        assertSame(facts, opening.facts)
        assertTrue(stored.facts.members.getValue(group).isEmpty())
        assertTrue(stored.facts.names.isEmpty())
        val journal = Journal(persistentListOf(Input.Choose(1, 1), Input.Timeout(0)))
        val route = DecisionReplay(
            stored, key, 3, true, result.attempts, journal, listOf(clock, clock), questions,
            setOf(0, 1), words, mapOf(0 to 1),
        )
        return Evidence(done, route, history, setOf(1))
    }

    private fun view(load: (Stored, Next.Episode) -> Evidence? = ::evidence) =
        DecisionTransition(done, roster, { selected }, load)

    @Test fun realFinishUsesOnlyThePreviousOpeningAndItsRevealedChanges() {
        val rows = view().decisions(key)
        assertEquals(listOf(Decision("a", " a ", clock, false), Decision("b", "τ", clock, true)), rows)
        assertEquals(1, prior.patience.size)
        assertEquals(1, reads)
        assertThrows(UnsupportedOperationException::class.java) { (rows as MutableList<*>).clear() }
        for (row in rows) {
            val fields = row.javaClass.declaredFields
            assertEquals(setOf("prompt", "chosen", "at", "byTimeout"), fields.map { it.name }.toSet())
            assertTrue(fields.all { it.type.isPrimitive || it.type == String::class.java })
        }
    }

    @Test fun unknownDuplicateAndAlteredRevealsSuppressEvenTheTap() {
        for (ids in listOf(emptySet(), setOf(1, 2), setOf(3))) {
            val page = view { row, opening -> Evidence(done, evidence(row, opening).route, history, ids) }
            assertTrue(page.decisions(key).isEmpty())
        }
        assertTrue(view { row, opening ->
            Evidence(done, evidence(row, opening).route, history + history.first(), setOf(1))
        }.decisions(key).isEmpty())
    }

    @Test fun missingTimeoutWordSuppressesTheWholePage() {
        words = Lexicon(emptyMap())
        assertTrue(view().decisions(key).isEmpty())
    }

    @Test fun activeForeignAndWithdrawnNeverStartReplay() {
        val page = view()
        assertTrue(page.decisions(key.copy(episode = 3)).isEmpty())
        assertTrue(page.decisions(key.copy(season = SeasonId("s2"))).isEmpty())
        selected = null
        assertTrue(page.decisions(key).isEmpty())
        selected = done
        assertTrue(page.decisions(key).isEmpty())
        assertEquals(0, reads)
    }

    @Test fun equalReplacementDuringReplayInvalidatesTheRead() {
        val page = view { row, opening ->
            selected = Checkpoint(done.selection, done.revision, null, done.results)
            evidence(row, opening)
        }
        assertTrue(page.decisions(key).isEmpty())
        assertEquals(1, reads)
    }

    @Test fun replacementDuringRevealFoldCannotPublish() {
        val page = view { row, opening ->
            val changes = Iterable {
                selected = initial
                history.iterator()
            }
            Evidence(done, evidence(row, opening).route, changes, setOf(1))
        }
        assertTrue(page.decisions(key).isEmpty())
    }

    @Test fun retireSurvivesRollbackDuringReplay() {
        lateinit var page: DecisionTransition
        page = view { row, opening ->
            page.retire()
            selected = initial
            selected = done
            evidence(row, opening)
        }
        assertTrue(page.decisions(key).isEmpty())
        assertTrue(page.decisions(key).isEmpty())
        assertEquals(1, reads)
    }

    @Test fun anotherSelectionCannotSupplyEvidenceEvenForTheSameStoredReference() {
        val other = Checkpoint(10, done.revision, null, done.results)
        val page = view { row, opening ->
            Evidence(other, evidence(row, opening).route, history, setOf(1))
        }
        assertTrue(page.decisions(key).isEmpty())
    }

    @Test fun nestedReadDoesNotStartAnotherReplay() {
        lateinit var page: DecisionTransition
        page = view { row, opening ->
            assertTrue(page.decisions(key).isEmpty())
            evidence(row, opening)
        }
        assertEquals(2, page.decisions(key).size)
        assertEquals(1, reads)
    }

    @Test fun firstOpeningHasOnlyRosterDefaults() {
        val page = view { stored, opening ->
            assertSame(previous, stored)
            assertEquals(Next.Episode(first, Carry(), facts), opening)
            reads++
            null
        }
        assertTrue(page.decisions(first).isEmpty())
        assertEquals(1, reads)
    }
}
