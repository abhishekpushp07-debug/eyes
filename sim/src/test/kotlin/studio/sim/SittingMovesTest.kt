package studio.sim

import org.junit.ClassRule
import org.junit.rules.TemporaryFolder
import studio.engine.vm.Input
import studio.engine.vm.Vm
import studio.engine.world.World
import studio.kernel.FlagId
import studio.script.model.ir.ChoiceResult
import studio.script.model.ir.ClaimId
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Target
import studio.script.model.ir.parts
import studio.script.model.story.Sitting
import studio.script.model.story.Sittings
import studio.script.model.story.question
import studio.testkit.Fixtures
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/**
 * What the robot expects of a paper before it lies on the table is what the machine then makes of it. Here Bea tells the hour
 * only to whoever asked about the label, the register opens only for whoever asked about the clerk, and two papers that
 * carry nothing leave the last question open.
 */
@Suppress("MagicNumber") // Papers of a small title, counted by hand.
internal class SittingMovesTest {
    private fun World.taken(ask: Int) = pending.attempt(ask).tried

    /** The machine refuses what he has had an answer to, so whoever offers it once more has the run end as a fault. */
    @Test
    fun whatHeExpectsOfAThingIsWhatTheMachineMakesOfIt() {
        val offers =
            rooms.flatMap { (pack, stands) ->
                stands.flatMap { room -> room.laid(pack).map { pack to room to it } }
            }
        for ((place, move) in offers) {
            val (pack, room) = place
            val ask = (move.input as Input.Submit).interaction
            val before = room.step.world.taken(ask)
            val next = Vm.apply(pack, room.step.world, move.input).getOrNull()
            assertNotNull(next, "${move.input} is refused, tried $before")
            val option = (next.world.taken(ask) - before).singleOrNull()
            assertEquals(option?.let { OptionKey(ask, it) }, move.key, "${move.input}, tried $before")
            val result = option?.let { pack.interactions[ask].options[it].result }
            assertEquals(result == ChoiceResult.RIGHT, move.right, "${move.input}")
        }
        val again =
            offers.count { (place, move) ->
                place.second.step.world
                    .taken((move.input as Input.Submit).interaction)
                    .isNotEmpty()
            }
        assertTrue(again > 0, "Nobody stands at a table where he was wrong before")
    }

    /** One by one, or in pairs where two are asked for, at every sentence: all that he holds or can read, and nothing else. */
    @Test
    fun everythingHeHoldsGoesOnTheTableAndNothingElse() {
        val (pack, stands) = rooms.entries.first()
        for (move in pack.sitting().moves.filter { it.kind in TABLES }) {
            val ask = assertNotNull(pack.question(move))
            val evenings = stands.filter { with(it.step.world.pending) { ask in optional || ask == interaction } }
            for (room in evenings) {
                val rows = room.rows(pack, ask)
                val papers = room.papers(pack, ask)
                assertEquals<Set<Target>>(papers, rows.flatMap { it.second }.toSet(), "At ${move.at}")
                assertEquals(setOf(move.voices), rows.map { it.second.size }.toSet(), "At ${move.at}")
                val ways = if (move.voices == 1) papers.size else papers.size * papers.size.dec() / 2
                val claims = rows.map { it.first }.toSet()
                // Only a paper that has had its answer is laid no more. What he has said in words takes none away from him.
                val tried =
                    room.step.world
                        .taken(ask)
                        .flatMap { pack.interactions[ask].options[it].targets }
                        .filterIsInstance<Target.Against>()
                assertEquals(claims.size * ways - tried.size, rows.toSet().size, "At ${move.at} after $tried: $rows")
                assertEquals(rows.toSet().size, rows.size, "The same twice at ${move.at}")
            }
            val had = evenings.map { with(it.step.world) { (TOLD in flags) to (OPENED in flags) } }
            assertEquals(setOf(true to false, false to true), had.toSet(), "At ${move.at}")
        }
    }

    private fun Road.rows(
        pack: EpisodePack,
        ask: Int,
    ): List<Pair<ClaimId, Set<Target>>> =
        laid(pack)
            .map { it.input as Input.Submit }
            .filter { it.interaction == ask }
            .map { it.target as Target.Against }
            .map { it.claim to it.target.things() }

    /** Counted from the evening itself: Bea told him, the register was opened, and what he was given he keeps. */
    private fun Road.papers(
        pack: EpisodePack,
        ask: Int,
    ): Set<Target> {
        val world = step.world
        val named =
            pack.interactions[ask]
                .options
                .flatMap { it.targets }
                .flatMap { it.things() }
        val lines = named.filter { it is Target.Line && OPENED in world.flags }
        val messages = named.filter { it is Target.Message && TOLD in world.flags }
        return (
            world.inventory.pins.keys
                .map(Target::Pin) + lines + messages
        ).toSet()
    }

    /** By the tenth hearing he carries sixty papers. What the question does not know lies there once, and not in every pair. */
    @Test
    fun aPaperThatTheQuestionDoesNotKnowIsLaidOnceBesideOneOfTheOthers() {
        val changed = temp.compilePractice({ it.replace(NAMED, "") })
        val pack = changed.episodes.first()
        val move = pack.sitting().moves.single { it.kind == Sitting.MoveKind.CHAIN }
        val ask = assertNotNull(pack.question(move))
        val roads = HearingRoads(changed.title, pack, pack.sitting()).apply { few() }
        val rows = roads.stands.values.flatMapTo(mutableSetOf()) { room -> room.rows(pack, ask).map { it.second } }
        val known =
            pack.interactions[ask]
                .options
                .flatMap { it.targets }
                .flatMapTo(mutableSetOf()) { it.things() }
        val strange = pack.pins.map { Target.Pin(it.id) } - known
        assertEquals(2, strange.size, "The label and the house rules")
        for (paper in strange) assertEquals(1, (rows.single { paper in it } - strange.toSet()).size, "$paper in $rows")
    }

    private fun Road.laid(pack: EpisodePack) = SittingMoves.moves(pack, step, hand)

    private fun Target.things(): Set<Target> = parts().flatMap { it.things() }.toSet().ifEmpty { setOf(this) }

    /** Seasons of the title as it is written, by the robots that every title is played with. */
    @Test
    fun aCampaignLaysPapersAndLetsABreathPass() {
        val written = EmittedTitle(Fixtures.repoRoot().resolve("titles/_fixtures/p70"), temp.newFolder().toPath())
        val pack = written.inputs.episodes.first()
        val laid = mutableSetOf<Pair<Int, Boolean>>()
        var silent = 0
        val campaign = Playtest(written.inputs.title, written.episodes, emptyList())
        for (seed in 1L..SEASONS) {
            val evenings = campaign.replay(seed)
            assertEquals(written.episodes.map { Stop.ENDED }, evenings.map { it.stop }, "Season $seed")
            val journal = evenings.first().journal
            silent += journal.count { it is Input.Timeout }
            for (paper in journal.filterIsInstance<Input.Submit>().filter { it.target is Target.Against }) {
                val takes = pack.interactions[paper.interaction].options.flatMap { it.targets }
                laid += paper.interaction to (paper.target in takes)
            }
        }
        assertTrue(silent > 0, "Nobody lets a breath pass")
        val (before, after, chain) =
            pack.sitting().moves.filter { it.kind in TABLES }.map {
                assertNotNull(
                    pack.question(it),
                )
            }
        // Before the sentence every paper is answered. After it, and at the chain, he is wrong too.
        assertEquals(setOf(before to true, after to true, after to false, chain to true, chain to false), laid)
    }

    private companion object {
        val TABLES = setOf(Sitting.MoveKind.EXHIBIT, Sitting.MoveKind.CHAIN)
        const val SEASONS = 60L
        const val TELLS = "09:07 Bea: I was at her side hatch"
        const val THEN = "09:07 Bea: I can't come"
        const val CUT = "id = \"P05\"\nsource = 'message(bea, 09:07, \"I was at her side hatch\")'"
        const val HINT = "event(\\\"On the envelope, in pencil: never wrong\\\")"
        const val NAMED =
            "[[choice.option]]\nat = \"The label and the house rules\"\n" +
                "targets = [\"against(shut, set(pin(P03), pin(P04)))\"]"
        val TOLD = FlagId("NINETY")
        val OPENED = FlagId("PROUD")

        @ClassRule
        @JvmField
        val temp = TemporaryFolder()

        fun EpisodePack.sitting(): Sitting =
            Sittings.TABLE
                .of(this)
                .orEmpty()
                .values
                .single()

        /** Every place where he has something to do, in each episode. */
        val rooms by lazy {
            data.episodes.associateWith { pack ->
                HearingRoads(data.title, pack, pack.sitting()).apply { few() }.stands.values
            }
        }
        val data by lazy {
            temp.compilePractice({ text ->
                text
                    .replace(TELLS, "% IF NINETY | She tells the hour\n$TELLS")
                    .replace(THEN, "% END\n$THEN")
                    .replace(CUT, "id = \"P05\"")
                    .replace("visibleFrom = \"P02\"", "visibleFrom = { episode = 1, anchor = \"$HINT\" }")
                    .replace("resolve = \"commit\"", "resolve = \"retry\"")
                    .replace("- [x] I have nothing more", "- [ok] I have nothing more")
            })
        }
    }
}
