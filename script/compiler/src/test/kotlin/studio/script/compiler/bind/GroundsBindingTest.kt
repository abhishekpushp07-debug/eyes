package studio.script.compiler.bind

import org.junit.Test
import studio.kernel.PinId
import studio.kernel.ProblemCode
import studio.script.compiler.CheckedSeason
import studio.script.compiler.check.CaseRules
import studio.script.model.ContactKind
import studio.script.model.ir.ClaimId
import studio.script.model.ir.Grounds
import studio.script.model.ir.SetOf
import studio.script.model.ir.Target
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull

internal class GroundsBindingTest {
    private fun paper(id: String): Target = Target.Pin(assertNotNull(PinId.of(id).getOrNull()))

    private fun CheckedSeason.targets(
        episode: Int,
        prompt: String,
    ): List<List<Target>> {
        val pack = episodes.map { it.pack }.single { it.header.episode == episode }
        return pack.interactions
            .single { prompt in it.prompt }
            .options
            .map { it.targets }
    }

    @Test
    fun aGoodCaseIsBound() {
        val title = WrittenTitle()
        val legs = listOf(SetOf(setOf(paper("P01"))), SetOf(setOf(paper("P02"), paper("P03")), enough = ONE))
        val bus = listOf(SetOf(setOf(paper("P04"))), SetOf(setOf(paper("P02"))))
        val (wick, noKey, noTime) = listOf(null, NONE, ONE).map { listOf(Grounds(legs, it)) }
        val all = listOf(wick, listOf(Grounds(bus)), noKey, noTime)
        assertEquals(all, title.season().targets(ONE, "Who could open it"))
        assertEquals(emptyList(), title.faults())
        assertEquals(
            emptyList(),
            firstCase(SECOND_GROUND to SECOND_GROUND + messages(FOUR)).faults(),
            "eight papers are not too many",
        )
    }

    @Test
    fun twoOfThreePapersCanBeAskedFor() {
        val title = firstCase(SECOND_GROUND to "2 of (pin(P02) | pin(P03) | pin(P04))")
        val right =
            assertIs<Grounds>(
                title
                    .season()
                    .targets(ONE, "Who could open it")
                    .first()
                    .single(),
            )
        assertEquals(SetOf(setOf(paper("P02"), paper("P03"), paper("P04")), enough = TWO), right.legs.last())
        assertEquals(emptyList(), title.faults())
        val spare = heardOnOneRoad("pin(P08) | pin(P09)" to "2 of (pin(P08) | pin(P09) | pin(P10))")
        assertEquals(emptyList(), spare.faults(), "two of the three are sure on every road")
    }

    /** The words of a message may hold any sign that parts a case. */
    @Test
    fun signsInsideQuotedWordsPartNothing() {
        val said = "Not me :) I was home, with | without a key."
        val title =
            firstCase(SECOND_GROUND to "pin(P02) | message(floor,08:42,\\\"$said\\\")")
                .change(FIRST_STORY, "Tarn: Not me." to "Tarn: $said")
        assertEquals(emptyList(), title.faults())
        val right =
            assertIs<Grounds>(
                title
                    .season()
                    .targets(ONE, "Who could open it")
                    .first()
                    .single(),
            )
        assertEquals(
            TWO,
            right.legs
                .last()
                .items.size,
        )
    }

    /** Too few papers and one too many are replies of their own, not a second way to be right. */
    @Test
    fun aWrongOptionMayAskForLessOrForMore() {
        val less =
            firstCase(
                SECOND_GROUND to "2 of ($SECOND_GROUND | pin(P04))",
                "lacks(2)" to "grounds(pin(P01), pin(P04))",
            )
        assertEquals(emptyList(), less.faults())
        val more = firstCase("lacks(2)" to "grounds(pin(P01), $SECOND_GROUND, pin(P04))")
        assertEquals(emptyList(), more.faults())
    }

    @Test
    fun aChosenSentenceKeepsItsOwnGrounds() {
        val title =
            thirdCase(
                "self, grounds(*)" to "self, grounds(pin(P07))",
                "other, grounds(*)" to "other, grounds(pin(P08))",
            ).remove(SEALS)
        assertEquals(emptyList(), title.faults())
        val first =
            title
                .season()
                .targets(THREE, "Say it once")
                .first()
                .single()
        assertEquals(Target.Against(ClaimId("self"), Grounds(listOf(SetOf(setOf(paper("P07")))))), first)
    }

    /** A paper that lies in the files holds a ground from the moment it can be seen there. */
    @Test
    fun aFileHoldsAGroundFromTheMomentItIsSeen() {
        fun withFile(visible: String): List<String> {
            val file = "[[file]]\nid = \"sheet\"\nfolder = \"papers\"\nname = \"Sheet\"\nkind = \"old-chat\"\n"
            val directory = "[[folder]]\nid = \"papers\"\nname = \"Papers\"\n$file"
            return heardOnOneRoad("pin(P08) | pin(P09)" to "file(sheet)")
                .write("files.toml", directory + "date = \"05 Mar 2031\"\nthread = \"tarn\"\nvisibleFrom = $visible\n")
                .faults()
        }
        val ground = "e3.bind.toml:1 Ground 3 of \"The one from the workshop\""
        assertEquals(emptyList(), withFile("\"always\""))
        assertEquals(emptyList(), withFile("{episode = 3, anchor = \"pin(P08)\"}"))
        val later = "$ground can never be held: file(sheet) comes after this question (e4 line 6)."
        assertEquals(listOf(later), withFile("{episode = 4, anchor = \"pin(P11)\"}"))
        val road = "file(sheet) comes only on the road WICK-QUIET (e3 line 17). $QUIET_FOR_EXAMPLE"
        assertEquals(listOf("$ground cannot be held on the road QUIET: $road"), withFile("\"P09\""))
    }

    /** So does a line of an old chat, from the moment a file with that chat can be seen. */
    @Test
    fun aLineOfAnOldChatHoldsAGroundOnceAFileWithItIsSeen() {
        fun year(
            visible: String,
            id: String = "year",
        ) = "[[file]]\nid = \"$id\"\nfolder = \"papers\"\nname = \"$id\"\nkind = \"old-chat\"\n" +
            "date = \"05 Mar 2031\"\nthread = \"old\"\nvisibleFrom = $visible\n"

        fun faults(files: String): List<String> =
            heardOnOneRoad("pin(P08) | pin(P09)" to "message(old,\\\"The key\\\")")
                .change(
                    THIRD_STORY,
                    "@ GROUP" to "@ ARCHIVE · Old\n27 Feb 2031 Tarn: The key hangs behind the clock.\n@ GROUP",
                ).change("cast.toml", "[[threads]]\nid = \"olm\"" to "$OLD_THREAD[[threads]]\nid = \"olm\"")
                .write("files.toml", "[[folder]]\nid = \"papers\"\nname = \"Papers\"\n$files")
                .faults()
        val ground = "e3.bind.toml:1 Ground 3 of \"The one from the workshop\""
        val paper = "message(old, \"The key hangs behind the clock.\")"
        val late = "{episode = 4, anchor = \"pin(P11)\"}"
        assertEquals(emptyList(), faults(year("\"always\"")))
        assertEquals(emptyList(), faults(year("{episode = 3, anchor = \"pin(P08)\"}")))
        assertEquals(emptyList(), faults(year(late) + year("\"always\"", "copy")))
        assertEquals(emptyList(), faults(year(late) + year("{episode = 3, anchor = \"pin(P08)\"}", "copy")))
        assertEquals(listOf("$ground can never be held: $paper never reaches him."), faults(""))
        assertEquals(
            listOf("$ground can never be held: $paper comes after this question (e4 line 6)."),
            faults(year(late)),
        )
        val road = "$paper comes only on the road WICK-QUIET (e3 line 19). $QUIET_FOR_EXAMPLE"
        assertEquals(listOf("$ground cannot be held on the road QUIET: $road"), faults(year("\"P09\"")))
    }

    /** Its own rule counts how many papers a ground wants. The fair play of all other questions has nothing to add. */
    @Test
    fun aCaseThatCannotBeHeldIsSaidByOneRuleOnly() {
        for (grounds in listOf("pin(P09)", "2 of (pin(P08) | pin(P09))")) {
            val season = heardOnOneRoad("pin(P08) | pin(P09)" to grounds).season()
            val paper = season.problems.filter { "P09" in it.message }
            assertEquals(listOf(ProblemCode.BIND_CASE_INVALID), paper.map { it.code }, grounds)
            assertEquals(emptyList(), season.problems.filter { it.code == ProblemCode.STORY_ANSWER_ABSENT }, grounds)
        }
    }

    @Test
    fun withoutABindingTheScriptIsAList() {
        val season = WrittenTitle().remove(FIRST).season()
        assertEquals(List(FOUR) { listOf(Target.Pick(it)) }, season.targets(ONE, "Who could open it"))
    }

    @Test
    fun aPinThatStillLiesThereMayHoldAGround() {
        val lying = "@ Olm\n08:55 Olm: So who"
        val title =
            firstCase(SECOND_GROUND to "pin(P04)", "\"lacks(2)\"]" to "\"lacks(2)\"]\n${offered("P04")}")
                .change(FIRST_STORY, "+ P04 | A bus ticket | Line 7, stamped 18.12.\n" to "")
                .change(FIRST_STORY, lying to "@ Olm\n+ P04 | A bus ticket | Line 7, stamped 18.12.\n08:55 Olm: So who")
        assertEquals(emptyList(), title.faults())
    }

    private companion object {
        const val NONE = 0
        const val ONE = 1
        const val TWO = 2
        const val THREE = 3
        const val FOUR = 4
    }
}
