package studio.script.compiler

import studio.kernel.FlagId
import studio.script.compiler.ast.Item
import studio.script.compiler.bind.written
import studio.script.model.ir.Op
import studio.script.model.ir.SetOf
import studio.script.model.ir.Target
import studio.script.model.story.Sitting
import studio.script.model.story.question
import studio.testkit.Fixtures
import kotlin.test.Test
import kotlin.test.assertEquals

/** The practice title of phase 70: what the script says at the end is what the sitting calls its outcome. */
internal class PracticeHearingTest {
    private val title = Fixtures.repoRoot().resolve("titles/_fixtures/p70")

    private fun sitting(number: Int): Pair<Room, Sitting> {
        val room = Room(title, number)
        assertEquals(emptyList(), room.problems.map { it.message })
        return room to room.sittings.values.single()
    }

    /** Every set of flags the player can leave with, the ruling he then reads and the degree that is written down. */
    private fun endings(
        number: Int,
        rulings: Map<String, String>,
        possible: (Set<String>) -> Boolean = { true },
    ): Set<String> {
        val (room, sitting) = sitting(number)
        val branches =
            room.anchors.items
                .filterIsInstance<Item.BranchOpen>()
                .filter { it.description in rulings }
        val names = sitting.degrees.flatMap { it.whenever?.flags.orEmpty() }.map { it.value } + branches.flags()
        return names.toSet().subsets().filter(possible).mapTo(mutableSetOf()) { held ->
            val flags = held.mapTo(mutableSetOf(), ::FlagId)
            val ruling = branches.single { it.expr.holds(flags) }.description
            val degree = sitting.degrees.first { it.whenever?.holds(flags) != false }.id
            assertEquals(rulings[ruling], degree, "$held reads \"$ruling\"")
            degree
        }
    }

    private fun List<Item.BranchOpen>.flags() = flatMap { it.expr.flags }.map { it.value }

    private fun Set<String>.subsets(): List<Set<String>> =
        fold(listOf(emptySet())) { sets, name -> sets + sets.map { it + name } }

    @Test
    fun theFourOutcomesOfTheHearingAreTheRulingsThePlayerReads() {
        val rulings =
            mapOf(
                "Struck" to "struck",
                "Reduced" to "reduced",
                "Upheld" to "upheld",
                "Put off, one voice" to "put-off",
                "Put off, the stamp" to "put-off",
                "Put off, the man in the lane" to "put-off",
            )
        val reached = endings(FIRST, rulings) { ("ALL" in it) != ("PART" in it) }
        assertEquals(setOf("struck", "reduced", "upheld", "put-off"), reached)
    }

    @Test
    fun theClockOfTheInterrogationRunsOutUnlessSheSigns() {
        val rulings =
            mapOf(
                "He caught his train" to "charged",
                "The slip is his problem now" to "cleared",
                "Until Monday" to "monday",
                "Nothing to hold her with" to "released",
            )
        assertEquals(rulings.values.toSet(), endings(SECOND, rulings))
    }

    /** The record counts down to the minute at which the clock on the wall says six, and whoever has not signed goes. */
    @Test
    fun theClockOnTheWallAndTheOneInTheRecordAreOne() {
        val (room, sitting) = sitting(SECOND)
        val six = room.pack.ops[room.pc("The clock over the door says six")] as Op.Narrate
        assertEquals(checkNotNull(six.at), checkNotNull(sitting.custody).until)
        val branches =
            room.anchors.items
                .filterIsInstance<Item.BranchOpen>()
                .associate { it.description to it.expr }
        val signed = setOf(FlagId("SIGNED"))
        for (others in listOf("CHAIR", "TALKED").toSet().subsets().map { it.map(::FlagId).toSet() }) {
            assertEquals(true, branches.getValue("Time").holds(others), "$others: the sergeant opens the door")
            assertEquals(false, branches.getValue("Time").holds(others + signed), "$others: she has signed")
        }
    }

    /** Three papers of hers and two that the driver speaks through: six ways, and never two of hers. */
    @Test
    fun whatCarriesItIsAChainOfTwoVoices() {
        val (room, sitting) = sitting(FIRST)
        val move = sitting.moves.single { it.kind == Sitting.MoveKind.CHAIN }
        val question = room.pack.interactions[checkNotNull(room.pack.question(move))]
        assertEquals("What carries it?" to "chain", question.prompt to question.tool)
        val hers = listOf("pin(P01)", "pin(P02)", "line(register, 4)")
        val driver = listOf("pin(P05)", "message(bea, \"I was at her side hatch \")")
        val ways =
            question.options
                .first()
                .targets
                .map { ((it as Target.Against).target as SetOf).written() }
        assertEquals(hers.flatMap { one -> driver.map { "$one and $it" } }, ways)
    }

    /** The one paper that kills the sentence. On any other the evening could still be played, and be about nothing. */
    @Test
    fun theRightPaperIsTheOneTheStoryIsAbout() {
        fun right(
            number: Int,
            asked: String,
        ) = sitting(number)
            .first.pack.interactions
            .single { it.prompt == asked }
            .options
            .flatMap { option -> option.targets.filterIsInstance<Target.Against>().map { option.label to it } }
            .map { (label, laid) -> listOf(label, laid.claim.value, laid.target.written()) }
        assertEquals(
            listOf(listOf("The receipt, stamped 21.12", "stamp", "pin(P01)")),
            right(FIRST, "What do you show Miss Odell now?"),
        )
        assertEquals(
            listOf(listOf("The custody sheet", "friday", "pin(P06)")),
            right(SECOND, "What do you show the inspector?"),
        )
    }

    private companion object {
        const val FIRST = 1
        const val SECOND = 2
    }
}
