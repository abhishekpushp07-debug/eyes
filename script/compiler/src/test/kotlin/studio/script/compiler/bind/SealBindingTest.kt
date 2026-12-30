package studio.script.compiler.bind

import org.junit.Test
import studio.kernel.Severity
import studio.script.compiler.CheckedSeason
import studio.script.model.ir.Body
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.OptionDef
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
import studio.script.model.ir.Target
import studio.script.model.pack.PackCodec
import studio.script.model.story.CaseTable
import studio.script.model.story.Mark
import studio.script.model.story.StoryEvents
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertTrue

internal class SealBindingTest {
    @Test
    fun aSealedChoiceAndASealedCase() {
        val title = WrittenTitle()
        assertEquals(emptyList(), title.faults())
        val season = title.season()
        assertEquals(listOf(StoryEvents.SEAL_CLOSED to "tuesday"), season.pills(TWO))
        assertEquals(listOf(StoryEvents.SEAL_CLOSED to "wednesday"), season.pills(THREE))
        assertEquals(TODAY.map { StoryEvents.SEAL_OPENED to it }, season.pills(FOUR))
        assertEquals(emptyList(), season.pills(ONE))
    }

    /** One stands right behind its question, the other right before the line at which it opens. */
    @Test
    fun theTableNamesTheQuestionAndTheLine() {
        val season = WrittenTitle().season()
        val seals = listOf(TWO, THREE).flatMap { episode -> season.seals(episode).map { episode to it } }
        assertEquals(TODAY, seals.map { (_, seal) -> seal.id })
        assertEquals(
            listOf("Put a name in the drawer.", "CASE · Say it once, for the drawer."),
            seals.map { season.asked(it) },
        )
        assertEquals(listOf("Here is what you wrote on Tuesday.", LAID), seals.map { (_, seal) -> season.behind(seal) })
        assertEquals(null, season.table(ONE))
    }

    /** The story waits at a closed envelope, which shows his question and nothing of ours. */
    @Test
    fun beforeItOpensHeHoldsTheEnvelope() {
        val season = WrittenTitle().season()
        val asked =
            listOf(TWO, THREE).flatMap {
                season.seals(it).map { seal ->
                    season.pack(it).interactions[seal.interaction]
                }
            }
        val envelopes =
            asked.map {
                val open = OptionDef(it.prompt, targets = listOf(Target.Pick(FIRST_OPTION)))
                InteractionDef(Presentation.TOOL, CaseTable.ENVELOPE, Resolution.COMMIT, it.prompt, null, listOf(open))
            }
        assertEquals(envelopes, season.pack(FOUR).interactions)
        val ops = season.pack(FOUR).ops
        val pills = ops.indices.filter { (ops[it] as? Op.Sys)?.event?.kind == StoryEvents.SEAL_OPENED }
        assertEquals(envelopes.indices.map { Op.Ask(it) }, pills.map { ops[it.dec()] })
    }

    @Test
    fun aSealMayOpenOnEveryRoadAtItsOwnLine() {
        val title = sealed(AT_LAID to """'$ON_NAMED', '$ON_NOBODY'""")
        assertEquals(emptyList(), title.faults())
        assertEquals(listOf("Yes. For himsel", "No. Nobody else"), title.season().openings(THREE).map { it.take(CUT) })
    }

    @Test
    fun aSealedProofTakesEveryPaperHeCanHold() {
        assertEquals(emptyList(), sealedProof("P01/P02/P03/P04/P05/P06/P07/P08/P09").faults())
    }

    /** The first two evenings both have a question called Reply. */
    @Test
    fun aSealTouchesNoOtherEpisodeWithTheSameWords() {
        val season = sealed("e2 Put a name in the drawer." to "e2 Reply").season()
        assertEquals(emptyList(), season.pills(ONE))
        assertEquals(listOf(StoryEvents.SEAL_CLOSED to "tuesday"), season.pills(TWO))
    }

    /** What he says himself differs, of course. What comes back to him does not. */
    @Test
    fun aSealedReplyDiffersOnlyInWhatHeSays() {
        assertEquals(emptyList(), sealedReply().faults())
    }

    /** An envelope that stays shut on one road is the writer's own choice: he hears of it, and the build goes on. */
    @Test
    fun anEnvelopeThatMayStayShutIsOnlyAWarning() {
        val title = sealedReply(AT_WROTE to """'e4 message(floor, 08:50, "Nobody told you")'""")
        val road = "For example: e1 line 12 > Say: \"Did you ask the others too?\""
        assertEquals(listOf("case.toml:4 On the road -QUIET it never opens. $road"), title.faults())
        assertEquals(
            Severity.WARNING,
            title
                .season()
                .problems
                .single { "never opens" in it.message }
                .severity,
        )
    }

    @Test
    fun aSealStaysInItsSeason() {
        val here = twoSeasons("'e4 message(olm, 08:41" to "'s1 e4 message(olm, 08:41")
        assertEquals(emptyList(), here.faults())
        assertEquals(TODAY, here.season().pills(FOUR).map { it.second })
        val there =
            twoSeasons(
                """'e4 message(olm, 08:41, "Here is what you wrote")""" to """'s2 e1 message(olm, 08:45, "You were")""",
            )
        assertEquals(listOf("case.toml:4 It opens in another season."), there.faults())
        assertEquals(emptyList(), there.season().pills(ONE))
    }

    /** What every option sets tells nobody which one it was. */
    @Test
    fun aFlagOfEveryOptionMayBeRead() {
        val named = listOf("{SAID_T}", "{SAID_W}", "{SAID_O}").map { it to "$it {NAMED}" }.toTypedArray()
        val title =
            WrittenTitle()
                .change(SECOND_STORY, *named)
                .change(
                    THIRD_STORY,
                    "08:55 Olm" to "% IF NAMED | He wrote something\n08:55 Olm",
                    "! 08:59" to "% END\n! 08:59",
                )
        assertEquals(emptyList(), title.faults())
    }

    @Test
    fun withoutTheFileThePacksAreAsBefore() {
        val without = WrittenTitle().remove(SEALS).change(THIRD, REST.first to REST.second, OWN.first to OWN.second)
        val empty = WrittenTitle().write(SEALS, "").change(THIRD, REST.first to REST.second, OWN.first to OWN.second)
        assertEquals(emptyList(), without.faults())
        for ((bare, same) in without.season().episodes.zip(empty.season().episodes)) {
            assertContentEquals(PackCodec.V1.encode(bare.pack), PackCodec.V1.encode(same.pack))
            assertEquals(null, CaseTable.TABLE.of(bare.pack))
        }
    }

    /** What stands on his phone under a condition tells him as much as a line does: here a device that one answer lets in. */
    @Test
    fun aDeviceThatOnlyOneAnswerLetsInTellsHim() {
        val device = "[[device]]\nid = \"tablet\"\nname = \"SM-T510\"\ngiven = \"SAID_T\"\n"
        val faults = WrittenTitle().write("book/watch.toml", device).faults()
        assertTrue(faults.any { it.startsWith("case.toml:3 SAID_T, which only some of the options set") }, "$faults")
    }

    @Test
    fun everyBadSealHasItsOneProblemAtItsLine() {
        assertEquals(
            badSeals.mapValues {
                it.value.first
            },
            badSeals.mapValues {
                it.value
                    .second()
                    .faults()
                    .joinToString("\n")
            },
        )
    }

    private fun CheckedSeason.pack(episode: Int) = episodes.single { it.pack.header.episode == episode }.pack

    private fun CheckedSeason.pills(episode: Int) =
        pack(episode)
            .ops
            .filterIsInstance<Op.Sys>()
            .filter { it.event.kind.startsWith("seal.") }
            .map { it.event.kind to it.event.fields["id"] }

    private fun CheckedSeason.table(episode: Int) = CaseTable.TABLE.of(pack(episode))

    private fun CheckedSeason.seals(episode: Int) = table(episode)?.seals.orEmpty()

    private fun CheckedSeason.asked(entry: Pair<Int, CaseTable.Seal>): String {
        val (episode, seal) = entry
        val ask = pack(episode).ops.indexOfFirst { it is Op.Ask && it.interaction == seal.interaction }
        assertEquals(StoryEvents.SEAL_CLOSED, (pack(episode).ops[ask.inc()] as Op.Sys).event.kind)
        return pack(episode).interactions[seal.interaction].prompt
    }

    private fun CheckedSeason.behind(seal: CaseTable.Seal) = behind(seal.opens.single())

    private fun CheckedSeason.behind(mark: Mark): String {
        val (episode, op) = mark as Mark.Reached
        assertEquals(StoryEvents.SEAL_OPENED, (pack(episode).ops[op] as Op.Sys).event.kind)
        return (pack(episode).ops[op.inc()] as Op.Say).body.let { (it as Body.Text).text }
    }

    private fun CheckedSeason.openings(episode: Int) = seals(episode).single().opens.map { behind(it) }

    private companion object {
        const val FIRST_OPTION = 0
        const val ONE = 1
        const val TWO = 2
        const val THREE = 3
        const val FOUR = 4
        const val CUT = 15
        const val LAID = "And this is what you laid down for me yesterday."
        val TODAY = listOf("tuesday", "wednesday")
    }
}
