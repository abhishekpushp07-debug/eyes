package studio.engine.query

import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import studio.engine.ColdFile
import studio.engine.ColdRoads
import studio.engine.query.RouteReport.*
import studio.engine.session.SeasonFlow.Checkpoint
import studio.engine.world.SeasonChange
import studio.engine.world.SeasonRow
import studio.engine.world.SeasonFacts
import studio.engine.world.SeasonRoster
import studio.kernel.ContactId
import studio.kernel.ThreadId

class RouteHistoryTest {
    private val one = Key("t", "mini", 1, 3)
    private val two = one.copy(episode = 2, revision = 5)
    private val members = listOf("-", "c").map { mapOf("members.room" to it) }
    private val paths = listOf("left", "stayed")
    private val first = Pack(
        one, "door", mapOf(
            "door" to Choice(paths.mapIndexed { i, path -> Option(4 + i, path, facts = members[i]) }),
            "left" to Block(11, "F", false, "end", "end"),
            "stayed" to Block(12, "F", false, "end", "end"),
            "end" to End,
        ),
    )
    private val second = Pack(two, "close", mapOf("close" to Choice(listOf(Option(1, "end"))), "end" to End))
    private val packs = listOf(first, second)
    private val ids = listOf(listOf("door"), listOf("close"))
    private val ledger = Ledger(
        listOf(one, two), listOf(Read(1, "left", 11, "F", false), Read(1, "stayed", 12, "F", false)), emptyList(),
    )
    @get:Rule val temp = TemporaryFolder()
    private val roads by lazy {
        val root = temp.root.toPath()
        ColdFile.main(arrayOf(root.toString()))
        List(2) { ColdFile.read(root.resolve("road$it")) }
    }

    private fun save(index: Int): MiniExport {
        val end = State(facts = members[index])
        val first = Finished(1, 3, listOf(Input("door", index)), end)
        val second = Finished(2, 5, listOf(Input("close", 0)), end)
        return MiniExport("t", "mini", true, listOf(first, second))
    }

    @Test fun equalSecondResultsKeepTheFirstBranchAndMembershipOnBothDays() {
        assertEquals(roads.first().results.last().result, roads.last().results.last().result)
        val graph = RouteReport(packs, ledger)
        for ((i, checkpoint) in roads.withIndex()) {
            val file = save(i)
            val checked = checkpoint.results.mapIndexed { n, stored ->
                val row = file.finished[n]
                row.copy(inputs = stored.routeInputs(packs[n], ids[n], row).filterNotNull())
            }
            val text = graph.render(file.copy(finished = checked))
            assertTrue("branch ${paths[i]} line ${11 + i}" in text)
            assertFalse("branch ${paths[1 - i]}" in text)
            val expected = "  facts members.room=${members[i].getValue("members.room")}"
            assertEquals(2, text.lineSequence().count { it == expected })
        }
    }

    @Test fun swappedPriorAndCopiedFinalFactsFailEvenWithMatchingChoices() {
        for ((i, checkpoint) in roads.withIndex()) {
            for ((n, stored) in checkpoint.results.withIndex()) {
                val row = save(i).finished[n]
                val other = save(1 - i).finished[n]
                assertThrows(IllegalArgumentException::class.java) {
                    stored.routeInputs(packs[n], ids[n], row.copy(end = other.end))
                }
            }
        }
    }

    @Test fun wrongCodeOrIdFailsBeforeTheOriginalReaderAndNoReaderMeansNoReport() {
        val state = roads.first()
        val file = save(0)
        var reads = 0
        fun refused(checkpoint: Checkpoint, first: Finished) {
            assertThrows(IllegalArgumentException::class.java) {
                val edited = file.copy(finished = listOf(first, file.finished.last()))
                checkpoint.routeExport(ColdRoads.one.season, packs, ledger, ids, edited, { checkpoint }) { _, _, _ ->
                    reads++
                    null
                }
            }
        }
        val row = file.finished.first()
        refused(state, row.copy(inputs = listOf(Input("door", 1))))
        refused(state, row.copy(inputs = listOf(Input("close", 0))))
        refused(state, row.copy(end = State()))
        refused(roads.last(), row)
        assertEquals(0, reads)
        refused(state, row)
        assertEquals(1, reads)
    }

    @Test fun noDisplayLabelMayBeSilentlyDroppedOrPrinted() {
        val stored = roads.first().results.first()
        val changes = listOf(
            SeasonChange.Named(ColdRoads.member, "name"), SeasonChange.Presence(ColdRoads.member, "line"),
        )
        for (change in changes) {
            val rows = listOf(SeasonRow(1, ColdRoads.room, change))
            val facts = checkNotNull(stored.facts.afterEpisode(ColdRoads.roster, rows, setOf(1)).getOrNull())
            assertThrows(IllegalArgumentException::class.java) {
                stored.copy(facts = facts).routeInputs(first, ids.first(), save(0).finished.first())
            }
        }
    }

    @Test fun emptyMarkerAndJoinedIdsCannotCollideWithMalformedSlugs() {
        val stored = roads.first().results.first()
        val row = save(0).finished.first()
        fun verify(room: ThreadId, people: List<ContactId>, value: String) {
            val roster = SeasonRoster(people.toSet(), mapOf(room to people), setOf(room))
            val facts = checkNotNull(SeasonFacts.start(roster).getOrNull())
            val edited = row.copy(end = State(facts = mapOf("members.$room" to value)))
            stored.copy(facts = facts).routeInputs(first, ids.first(), edited)
        }
        verify(ColdRoads.room, listOf(ContactId("c"), ContactId("d")), "c.d")
        for (bad in listOf("-", "c.d", "")) {
            assertThrows(IllegalArgumentException::class.java) { verify(ColdRoads.room, listOf(ContactId(bad)), bad) }
        }
        assertThrows(IllegalArgumentException::class.java) { verify(ThreadId("a.b"), emptyList(), "-") }
        assertThrows(IllegalArgumentException::class.java) {
            verify(ColdRoads.room, listOf(ContactId("d"), ContactId("c")), "c.d")
        }
    }
}
