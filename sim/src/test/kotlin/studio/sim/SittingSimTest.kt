package studio.sim

import org.junit.ClassRule
import org.junit.rules.TemporaryFolder
import studio.engine.sitting.SittingView
import studio.engine.vm.Input
import studio.script.model.ir.Target
import studio.script.model.story.Sitting
import studio.script.model.story.Sittings
import studio.script.model.story.question
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** The robot goes to the hearing of the practice title, and a second clerk takes the minutes. */
internal class SittingSimTest {
    private val sitting =
        Sittings.TABLE
            .of(pack)
            .orEmpty()
            .values
            .single()
    private val roads = HearingRoads(data.title, pack, sitting)
    private val records = HearingRecords(data.title, pack)
    private val minutes =
        HearingMinutes(
            pack,
            sitting,
            data.title.cast.contacts
                .associate { it.name to it.id },
            ::paper,
        )

    private fun paper(item: Target): String =
        when (item) {
            is Target.Pin -> pack.pins.first { it.id == item.id }.title
            is Target.Line -> "Night register, page 40, “4471 · in, shelf C”"
            is Target.File -> "Repair note"
            else -> "Bea, “$DRIVER”"
        }

    /** The last row before the bench rises. */
    private fun closing(road: Road) = minutes.rows(road.step.world).last().seq

    private fun reopened(road: Road): SittingView =
        assertNotNull(records.open(road.journal, road.step.world, closing(road)), "The save has no sitting")

    /** The outcome is the last line and nobody says it. All the others are compared one by one. */
    private fun compare(
        road: Road,
        view: SittingView,
    ) {
        val lines = view.record.lines
        assertEquals(minutes.of(road), lines.dropLast(OUTCOME).map(::Minute), "${road.given}")
        assertEquals(Minute(null, assertNotNull(view.outcome)), Minute(lines.last()))
    }

    @Test
    fun everyRoadHasItsRecordAndOneOfTheFourOutcomes() {
        val outcomes = mutableSetOf<String?>()
        val evenings = mutableSetOf<Any>()
        roads.all { road ->
            // What he wrote to his client before they went in is no line of the record. The rest is the same evening.
            if (evenings.add(road.answers to minutes.rows(road.step.world).map { it.beats })) {
                val view = reopened(road)
                compare(road, view)
                outcomes += view.outcome
            }
        }
        assertEquals(sitting.degrees.map { it.words }.toSet<String?>(), outcomes)
    }

    @Test
    fun whateverHeLaysDownStandsThereAsHeLaidIt() {
        val few = roads.few()
        val held =
            few
                .first()
                .step.world.inventory.pins.keys
        val shown = roads.tried.filterIsInstance<Input.Submit>()
        for (move in sitting.moves.filter { it.kind == Sitting.MoveKind.EXHIBIT }) {
            val laid =
                shown
                    .filter {
                        it.interaction ==
                            pack.question(
                                move,
                            )
                    }.mapNotNull { it.target as? Target.Against }
            val claims = laid.map { it.claim }.toSet()
            assertTrue(claims.isNotEmpty(), "Nothing is laid at ${move.at}")
            for (claim in claims) {
                assertEquals(emptySet(), held - laid.filter { it.claim == claim }.pins(), "Never put to $claim")
            }
        }
        for (road in few) compare(road, reopened(road))
    }

    private fun List<Target.Against>.pins() = mapNotNull { (it.target as? Target.Pin)?.id }.toSet()

    @Test
    fun theRecordOfAnEveningIsTheOneItsSaveGivesBack() {
        val met = mutableSetOf<Any>()
        val some =
            roads.few().filter { road ->
                (road.answers + road.inputs.filter(::plain)).filter(met::add).isNotEmpty()
            }
        assertEquals(emptySet(), sitting.answers() - met, "Nobody gives this answer")
        assertTrue(met.any { it is Input.Timeout }, "He never lets a clock run out")
        for (road in some) {
            val evening = HearingEvening(data.title, pack, road, closing(road))
            assertEquals(road.journal, evening.saved)
            compare(road, evening.seen)
            compare(road, assertNotNull(records.open(evening.saved, road.step.world, closing(road))))
        }
    }

    /** Of the many papers that lead to one answer the first will do. */
    private fun plain(input: Input) = input !is Input.Submit

    /** Every option of every move. */
    private fun Sitting.answers(): Set<Pair<Int, Int>> =
        moves
            .mapNotNull(pack::question)
            .flatMap { ask ->
                pack.interactions[ask]
                    .options.indices
                    .map { ask to it }
            }.toSet()

    private companion object {
        const val OUTCOME = 1
        const val DRIVER =
            "I was at her side hatch at ten past nine. She took his parcel in while I signed for my crates."

        @ClassRule
        @JvmField
        val temp = TemporaryFolder()
        val data by lazy { temp.compilePractice() }
        val pack get() = data.episodes.first()
    }
}
