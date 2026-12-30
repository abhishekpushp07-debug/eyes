package studio.sim

import org.junit.ClassRule
import org.junit.rules.TemporaryFolder
import studio.engine.sitting.SittingView
import studio.engine.vm.Input
import studio.engine.vm.Journal
import studio.script.model.ir.EpisodePack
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
    private val sitting = pack.sitting()
    private val roads = HearingRoads(data.title, pack, sitting)
    private val records = HearingRecords(data.title, pack)
    private val minutes = minutes(pack, sitting)

    private fun minutes(
        pack: EpisodePack,
        sitting: Sitting,
    ) = HearingMinutes(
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

    /** Few roads, and on them every answer and every clock. */
    private fun some(met: MutableSet<Any> = mutableSetOf()): List<Road> =
        roads.few().filter { road -> (road.answers + road.inputs.filter(::plain)).filter(met::add).isNotEmpty() }

    /** The phone goes into the pocket after every answer. Whoever takes it out again sits in the same room. */
    @Test
    fun whoeverComesBackFindsTheRoomAsHeLeftIt() {
        val asked = mutableSetOf<Int?>()
        for (road in some()) {
            for ((left, save) in HearingEvening(data.title, pack, road, closing(road)).left()) {
                val back = assertNotNull(records.open(save))
                assertEquals(left.facts(), back.facts(), "${road.given}")
                asked += back.move?.ask
            }
        }
        assertEquals(sitting.moves.mapNotNull(pack::question).toSet(), asked - null)
    }

    private fun SittingView.facts() =
        listOf(floor, speaker, asked, move?.ask, outcome, called, exhibits.map { Triple(it.mark, it.by, it.label) }) +
            record.lines.map { Minute(it) to it.at }

    /**
     * The robot speaks to the machine. A player has only his table: what the robot lays there he can lay there too, and at
     * every question there is a paper he can lay the moment the words are said, without a look at the record.
     */
    @Test
    fun whatTheRobotLaysAPlayerCanLay() {
        for (pack in data.episodes) {
            val sitting = pack.sitting()
            val roads = HearingRoads(data.title, pack, sitting)
            val minutes = minutes(pack, sitting)
            val few = roads.few()
            val papers = roads.accepted.filterIsInstance<Input.Submit>().filter { it.target is Target.Against }
            val evenings =
                few.map {
                    HearingEvening(
                        data.title,
                        pack,
                        it,
                        minutes.rows(it.step.world).last().seq,
                        papers,
                    )
                }
            val laid = evenings.flatMap { it.laid.entries }.filter { it.key in papers }
            assertEquals(emptySet(), laid.filterNot { it.value }.map { it.key }.toSet(), pack.header.name)
            val now = evenings.flatMap { it.atOnce }.toSet()
            val tables =
                sitting.moves.filter {
                    it.kind == Sitting.MoveKind.EXHIBIT || it.kind == Sitting.MoveKind.CHAIN
                }
            assertEquals(tables.mapNotNull(pack::question).toSet(), now, pack.header.name)
        }
    }

    private fun EpisodePack.sitting(): Sitting =
        Sittings.TABLE
            .of(this)
            .orEmpty()
            .values
            .single()

    @Test
    fun theRecordOfAnEveningIsTheOneItsSaveGivesBack() {
        val met = mutableSetOf<Any>()
        val some = some(met)
        assertEquals(sitting.beside(), sitting.answers() - met, "Nobody gives this answer")
        assertTrue(met.any { it is Input.Timeout }, "He never lets a clock run out")
        for (road in some) {
            val evening = HearingEvening(data.title, pack, road, closing(road))
            assertEquals(road.journal.kept(), evening.saved.kept())
            compare(road, evening.seen)
            compare(road, assertNotNull(records.open(evening.saved, road.step.world, closing(road))))
        }
    }

    /** Of a thing that answered nothing only the miss is kept, and not which thing it was. */
    private fun Journal.kept(): List<Any> =
        inputs.map { input ->
            if (input is Input.Submit && input.option == MISSED) input.interaction else input
        }

    /** Of the many papers that lead to one answer the first will do. */
    private fun plain(input: Input) = input !is Input.Submit

    /** The words at a table that lies open while he is asked something else. They stand in the script and not in the room. */
    private fun Sitting.beside(): Set<Pair<Int, Int>> =
        moves
            .filter { it.kind == Sitting.MoveKind.EXHIBIT }
            .mapNotNull(pack::question)
            .flatMap { ask ->
                val options = pack.interactions[ask].options
                options.indices.filter { options[it].targets.all { thing -> thing is Target.Pick } }.map { ask to it }
            }.toSet()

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

        /** How the journal writes that nothing took it. */
        const val MISSED = -1
        const val DRIVER =
            "I was at her side hatch at ten past nine. She took his parcel in while I signed for my crates."

        @ClassRule
        @JvmField
        val temp = TemporaryFolder()
        val data by lazy { temp.compilePractice() }
        val pack get() = data.episodes.first()
    }
}
