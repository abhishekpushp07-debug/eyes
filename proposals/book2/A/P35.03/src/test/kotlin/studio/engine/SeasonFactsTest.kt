package studio.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import studio.engine.world.SeasonChange
import studio.engine.world.SeasonChange.Joined
import studio.engine.world.SeasonChange.Named
import studio.engine.world.SeasonChange.Presence
import studio.engine.world.SeasonChange.Removed
import studio.engine.world.SeasonFacts
import studio.engine.world.SeasonRoster
import studio.engine.world.SeasonRow
import studio.kernel.ContactId
import studio.kernel.Outcome
import studio.kernel.ProblemCode
import studio.kernel.ThreadId
import kotlin.random.Random

internal class SeasonFactsTest {
    private val blue = ThreadId("blue")
    private val green = ThreadId("green")
    private val lateThread = ThreadId("late")
    private val a = ContactId("a")
    private val b = ContactId("b")
    private val c = ContactId("c")
    private val roster =
        SeasonRoster(
            contacts = setOf(a, b, c),
            defaults = mapOf(blue to listOf(a, b, c), green to listOf(b), lateThread to emptyList()),
            preexisting = setOf(blue, green),
        )

    private fun Outcome<SeasonFacts>.facts(): SeasonFacts = checkNotNull(getOrNull()) { problemsOrEmpty() }

    private fun Outcome<SeasonFacts>.rejected() {
        assertTrue(this is Outcome.Err)
        assertEquals(ProblemCode.ENGINE_INVARIANT, problemsOrEmpty().single().code)
    }

    @Test
    fun threeRoutesInheritOnlyTheFifthEpisodesRevealedRemovals() {
        var prior = SeasonFacts.start(roster).facts()
        repeat(4) { prior = prior.afterEpisode(roster, listOf(SeasonRow(1, blue)), setOf(1)).facts() }
        val fifth =
            listOf(
                SeasonRow(2, blue, Removed(b)),
                SeasonRow(5, blue, Removed(b)),
                SeasonRow(9, blue, Removed(b)),
                SeasonRow(12, lateThread, Named(b, "hidden")),
            )
        val routes = listOf(setOf(2, 5), setOf(9), emptySet<Int>())
        for ((road, revealed) in routes.withIndex()) {
            val opening = prior.afterEpisode(roster, fifth, revealed).facts()
            val expected = if (road == 2) listOf(a, b, c) else listOf(a, c)
            assertEquals("road=$road", expected, opening.members[blue])
            assertEquals(listOf(b), opening.members[green])
            assertEquals(roster.preexisting, opening.threads)
            assertTrue(opening.names.isEmpty())
            assertEquals(opening, opening.afterEpisode(roster, listOf(SeasonRow(1, blue)), setOf(1)).facts())
        }
        assertEquals(listOf(a, b, c), prior.members[blue])
    }

    @Test
    fun removingTheLastMemberSurvivesActivityAndRepeatedJoinsPreserveOrder() {
        val first = SeasonFacts.start(roster).facts()
        val empty = first.afterEpisode(roster, listOf(SeasonRow(1, green, Removed(b))), setOf(1)).facts()
        assertEquals(emptyList<ContactId>(), empty.members[green])
        val history =
            listOf(
                SeasonRow(1, green),
                SeasonRow(2, blue, Removed(a)),
                SeasonRow(3, blue, Joined(c)),
                SeasonRow(4, blue, Joined(a)),
                SeasonRow(5, blue, Joined(a)),
            )
        val later = empty.afterEpisode(roster, history, (1..5).toSet()).facts()
        assertEquals(emptyList<ContactId>(), later.members[green])
        assertEquals(listOf(b, c, a), later.members[blue])
        assertEquals(listOf(b), first.members[green])
    }

    @Test
    fun globalSequenceWinsOverThreadIterationAndSequenceResetsEachEpisode() {
        val history =
            listOf(
                SeasonRow(6, lateThread, Named(a, "New name")),
                SeasonRow(8, lateThread, Presence(a, "line two")),
                SeasonRow(1, blue, Presence(a, "line one")),
                SeasonRow(3, blue, Named(a, "First name")),
                SeasonRow(9, blue, Named(a, "unseen")),
            )
        val first = SeasonFacts.start(roster).facts()
        val next = first.afterEpisode(roster, history, setOf(1, 3, 6, 8)).facts()
        assertEquals(mapOf(a to "New name"), next.names)
        assertEquals(mapOf(a to "line two"), next.presence)
        assertEquals(setOf(blue, green, lateThread), next.threads)
        val reset = next.afterEpisode(roster, listOf(SeasonRow(1, blue, Presence(a, " "))), setOf(1)).facts()
        assertTrue(reset.presence.isEmpty())
        assertEquals(next.names, reset.names)
        assertEquals(mapOf(a to "line two"), next.presence)
    }

    @Test
    fun lateOpeningUsesCastDefaultsOnlyOnceAndNeverReadsHiddenChanges() {
        val people = mutableListOf(b, c)
        val updated = SeasonRoster(roster.contacts, roster.defaults + (lateThread to people), roster.preexisting)
        val first = SeasonFacts.start(updated).facts()
        val hidden = SeasonRow(2, ThreadId("absent"), Joined(ContactId("absent")))
        val opened = first.afterEpisode(updated, listOf(hidden, SeasonRow(1, lateThread)), setOf(1)).facts()
        people.clear()
        assertEquals(listOf(b, c), opened.members[lateThread])
        assertEquals(roster.preexisting, first.threads)
        val later = opened.afterEpisode(updated, listOf(SeasonRow(1, lateThread)), setOf(1)).facts()
        assertEquals(opened, later)
    }

    @Test
    fun missingDuplicateAndSeedSequencesCannotMasqueradeAsRevealedRows() {
        val before = SeasonFacts.start(roster).facts()
        val history = listOf(SeasonRow(-1, green), SeasonRow(0, green), SeasonRow(2, blue), SeasonRow(2, green))
        for (seq in listOf(-1, 0, 1, 2)) {
            before.afterEpisode(roster, history, setOf(seq)).rejected()
        }
        assertEquals(before, before.afterEpisode(roster, history, emptySet()).facts())
    }

    @Test
    fun lazyHistoryCannotReplaceAVisibilityDecisionOrChangeTheInitialRoster() {
        val people = mutableListOf(a, b)
        val updated = SeasonRoster(roster.contacts, roster.defaults + (lateThread to people), roster.preexisting)
        val first = SeasonFacts.start(updated).facts()
        val revealed = mutableSetOf(1)
        val history =
            sequence {
                revealed.clear()
                revealed.add(2)
                people.clear()
                yield(SeasonRow(2, lateThread, Named(c, "hidden")))
                yield(SeasonRow(1, lateThread, Removed(b)))
            }
        val later = first.afterEpisode(updated, history.asIterable(), revealed).facts()
        assertEquals(listOf(a), later.members[lateThread])
        assertTrue(later.names.isEmpty())
    }

    @Test
    fun malformedVisibleChangesFailAtomically() {
        val before = SeasonFacts.start(roster).facts()
        val unknown = ContactId("absent")
        val bad =
            listOf(
                SeasonRow(2, ThreadId("absent")),
                SeasonRow(2, green, Joined(unknown)),
                SeasonRow(2, green, Removed(unknown)),
                SeasonRow(2, green, Presence(unknown, "here")),
                SeasonRow(2, green, Named(unknown, "late")),
                SeasonRow(2, green, Named(a, " ")),
            )
        for (row in bad) {
            before.afterEpisode(roster, listOf(SeasonRow(1, blue, Removed(b)), row), setOf(1, 2)).rejected()
        }
        assertEquals(SeasonFacts.start(roster).facts(), before)
        SeasonFacts.start(SeasonRoster(roster.contacts, roster.defaults, setOf(ThreadId("absent")))).rejected()
        SeasonFacts.start(SeasonRoster(roster.contacts, mapOf(blue to listOf(a, a)), setOf(blue))).rejected()
        SeasonFacts.start(SeasonRoster(setOf(a, b), roster.defaults, roster.preexisting)).rejected()
    }

    @Test
    fun retainedCollectionsAndNestedListsCannotBeMutatedThroughCasts() {
        val first = SeasonFacts.start(roster).facts()
        val history = listOf(SeasonRow(1, blue, Named(a, "name")), SeasonRow(2, blue, Presence(a, "away")))
        val next = first.afterEpisode(roster, history, setOf(1, 2)).facts()
        assertThrows(UnsupportedOperationException::class.java) { (next.members as MutableMap<*, *>).clear() }
        assertThrows(UnsupportedOperationException::class.java) {
            (next.members.getValue(blue) as MutableList<*>).clear()
        }
        assertThrows(UnsupportedOperationException::class.java) { (next.names as MutableMap<*, *>).clear() }
        assertThrows(UnsupportedOperationException::class.java) { (next.presence as MutableMap<*, *>).clear() }
        assertThrows(UnsupportedOperationException::class.java) { (next.threads as MutableSet<*>).clear() }
    }

    @Test
    fun twoHundredSixEpisodeRoutesMatchAnIndependentFullHistoryOracleAtEveryBoundary() {
        repeat(200) { seed ->
            val random = Random(seed)
            val allVisible = mutableListOf<SeasonRow>()
            var retained = SeasonFacts.start(roster).facts()
            repeat(6) { episode ->
                val rows = List(20) { index -> random.row(index * 2 + 1) }
                val visible = rows.filter { random.nextBoolean() }
                allVisible.addAll(visible)
                val revealed = visible.mapTo(mutableSetOf()) { it.seq }
                retained = retained.afterEpisode(roster, rows.shuffled(random), revealed).facts()
                compareHistory(allVisible, retained, "seed=$seed episode=${episode + 1}")
            }
        }
    }

    private fun Random.row(seq: Int): SeasonRow {
        val thread = roster.defaults.keys.random(this)
        val contact = roster.contacts.random(this)
        val change =
            when (nextInt(6)) {
                0 -> Joined(contact)
                1 -> Removed(contact)
                2 -> Presence(contact, "label-${nextInt(4)}")
                3 -> Presence(contact, "")
                4 -> Named(contact, "name-${nextInt(8)}")
                else -> SeasonChange.Activity
            }
        return SeasonRow(seq, thread, change)
    }

    /**
     * Query the original chronological rows independently for each contact.
     * An initial member keeps its place until removal. Otherwise the first join
     * after the last removal determines both membership and final list position.
     */
    private fun compareHistory(history: List<SeasonRow>, actual: SeasonFacts, context: String) {
        val threads = roster.preexisting + history.map { it.thread }
        val members =
            threads.associateWith { thread ->
                val defaults = roster.defaults.getValue(thread)
                val events = history.filter { it.thread == thread }.map { it.change }
                roster.contacts
                    .mapNotNull { id ->
                        val lastRemoval = events.indexOfLast { it == Removed(id) }
                        val index =
                            if (lastRemoval == -1 && id in defaults) {
                                defaults.indexOf(id)
                            } else {
                                val join = events.indices.firstOrNull { it > lastRemoval && events[it] == Joined(id) }
                                if (join == null) return@mapNotNull null
                                defaults.size + join
                            }
                        id to index
                    }.sortedBy { it.second }
                    .map { it.first }
            }
        val events = history.map { it.change }
        val labels =
            events
                .filterIsInstance<Presence>()
                .associate { it.contact to it.line }
                .filterValues(String::isNotBlank)
        val names = events.filterIsInstance<Named>().associate { it.contact to it.name }
        assertEquals(context, threads, actual.threads)
        assertEquals(context, members, actual.members)
        assertEquals(context, labels, actual.presence)
        assertEquals(context, names, actual.names)
    }
}
