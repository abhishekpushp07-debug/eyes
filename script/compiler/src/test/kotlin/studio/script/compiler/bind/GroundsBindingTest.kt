package studio.script.compiler.bind

import org.junit.Test
import studio.kernel.PinId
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

private const val FIRST = "seasons/s1/e1.bind.toml"
private const val THIRD = "seasons/s1/e3.bind.toml"
private const val FIRST_STORY = "seasons/s1/e1.story"
private const val THIRD_STORY = "seasons/s1/e3.story"
private const val QUIET_FOR_EXAMPLE = "For example: e1 line 12 > Say: \"I will tell nobody that you asked.\""
private const val SECOND_GROUND = "pin(P02) | pin(P03)"

internal class GroundsBindingTest {
    private val sentences =
        """
        [[choice]]
        at = "CASE · Say it once"
        present = "tool"
        tool = "case"
        [[choice.claim]]
        id = "self"
        from = 'text("He took it for himself")'
        [[choice.claim]]
        id = "other"
        from = 'text("He took it for somebody")'
        [[choice.option]]
        at = "He took it for himself"
        targets = ["against(self, grounds(*))"]
        [[choice.option]]
        at = "He took it for somebody"
        targets = ["against(other, grounds(*))"]
        """.trimIndent()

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

    private fun offered(pin: String) = "[[pin]]\nid = \"$pin\"\ngrant = \"manual\"\nsource = \"scene\"\n"

    private fun first(vararg changes: Pair<String, String>) = WrittenTitle().change(FIRST, *changes)

    /** What the porter said reaches him only when he named somebody and did not keep silent. */
    private fun heardOnOneRoad(grounds: Pair<String, String>) =
        WrittenTitle()
            .change(THIRD_STORY, "+ P09 |" to "% IF WICK-QUIET | Named\n+ P09 |", "@ Files" to "% END\n@ Files")
            .change(THIRD, grounds)

    private fun withSentences(vararg changes: Pair<String, String>): WrittenTitle {
        val more = changes.fold(sentences) { text, (old, new) -> text.replace(old, new) }
        val last = "targets = [\"lacks(3)\"]"
        return WrittenTitle().change(THIRD, last to "$last\n$more")
    }

    @Test
    fun aGoodCaseIsBound() {
        val title = WrittenTitle()
        val legs = listOf(SetOf(setOf(paper("P01"))), SetOf(setOf(paper("P02"), paper("P03")), enough = ONE))
        val all = listOf(null, NONE, ONE).map { listOf(Grounds(legs, it)) }
        assertEquals(all, title.season().targets(ONE, "Who could open it"))
        assertEquals(emptyList(), title.faults())
        assertEquals(
            emptyList(),
            first(SECOND_GROUND to "$SECOND_GROUND$more").faults(),
            "eight papers are not too many",
        )
    }

    @Test
    fun twoOfThreePapersCanBeAskedFor() {
        val title = first(SECOND_GROUND to "2 of (pin(P02) | pin(P03) | pin(P04))")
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

    @Test
    fun aChosenSentenceKeepsItsOwnGrounds() {
        val title =
            withSentences(
                "self, grounds(*)" to "self, grounds(pin(P07))",
                "other, grounds(*)" to "other, grounds(pin(P08))",
            )
        assertEquals(emptyList(), title.faults())
        val first =
            title
                .season()
                .targets(THREE, "Say it once")
                .first()
                .single()
        assertEquals(Target.Against(ClaimId("self"), Grounds(listOf(SetOf(setOf(paper("P07")))))), first)
    }

    @Test
    fun aSealedCaseTakesAnything() {
        val title = withSentences()
        val season = title.season()
        val last = season.targets(THREE, "Say it once").last()
        assertEquals(listOf(Target.Against(ClaimId("other"), Grounds(emptyList()))), last)
        val me =
            title.source.cast.contacts
                .single { it.kind == ContactKind.ME }
                .id
        val rules = CaseRules(season.tree, season.episodes, me)
        assertEquals(emptyList(), rules.check(sealed = setOf(THREE to ONE)))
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

    @Test
    fun withoutABindingTheScriptIsAList() {
        val season = WrittenTitle().remove(FIRST).season()
        assertEquals(List(THREE) { listOf(Target.Pick(it)) }, season.targets(ONE, "Who could open it"))
    }

    @Test
    fun aPinThatStillLiesThereMayHoldAGround() {
        val lying = "@ Olm\n08:55 Olm: So who"
        val title =
            first(SECOND_GROUND to "pin(P04)", "\"lacks(2)\"]" to "\"lacks(2)\"]\n${offered("P04")}")
                .change(FIRST_STORY, "+ P04 | A bus ticket | Line 7, stamped 18.12.\n" to "")
                .change(FIRST_STORY, lying to "@ Olm\n+ P04 | A bus ticket | Line 7, stamped 18.12.\n08:55 Olm: So who")
        assertEquals(emptyList(), title.faults())
    }

    @Test
    fun everyBadCaseHasItsOneProblemAtItsLine() {
        val found = bad.keys.associateWith { bad.getValue(it).faults().single() }
        assertEquals(expected, found)
    }

    private val wick = "\"Wick, with the second key\""
    private val expected =
        mapOf(
            "nine papers" to "e1.bind.toml:1 This case names 9 papers, and no more than 8 fit on the table.",
            "no such ground" to "e1.bind.toml:1 lacks(3): the right case $wick has 2 grounds, counted from 1.",
            "said twice" to
                "e1.bind.toml:1 lacks(1) stands twice, on \"No key\" and \"No time\". Only the first would ever speak.",
            "a right option that lacks" to
                "e1.bind.toml:1 lacks(2) stands on a right option. A right case lacks nothing.",
            "never speaks" to
                "e1.bind.toml:1 \"No time\" can never come: whatever he lays for it, an option above it takes first.",
            "two that are right" to
                "e1.bind.toml:1 $wick and \"No time\" are both met by pin(P01) with pin(P03). " +
                "Give one of them a paper that the other does not take.",
            "a wrong one that takes the right papers" to
                "e1.bind.toml:1 $wick and \"No time\" are both met by pin(P01) with pin(P03). " +
                "Give one of them a paper that the other does not take.",
            "only one of the two is sure" to
                "e3.bind.toml:1 Ground 3 of \"The one from the workshop\" cannot be held on the road QUIET: " +
                "pin(P09) comes only on the road WICK-QUIET (e3 line 17); " +
                "pin(P11) comes after this question (e4 line 6). " +
                QUIET_FOR_EXAMPLE,
            "on one road only" to
                "e3.bind.toml:1 Ground 3 of \"The one from the workshop\" cannot be held on the road QUIET: " +
                "pin(P09) comes only on the road WICK-QUIET (e3 line 17). " +
                QUIET_FOR_EXAMPLE,
            "others said it before" to
                "e1.bind.toml:1 Ground 2 of $wick can never be held: " +
                "message(olm, \"Keep the sheet. I have to answer\") comes after this question (e1 line 30).",
            "comes later" to
                "e1.bind.toml:1 Ground 2 of $wick can never be held: pin(P05) comes after this question (e2 line 7).",
            "left lying" to
                "e1.bind.toml:1 Ground 2 of $wick can never be held: " +
                "pin(P02) is only offered, and the offer can pass (e1 line 17).",
            "not sealed" to
                "e3.bind.toml:18 grounds(*) on \"He took it for himself\" takes anything, so nobody could be wrong. " +
                "Write what the case stands on, or seal the question in book/case.toml.",
            "a sentence nobody wrote" to
                "e3.bind.toml:18 A [[choice.claim]] has to quote the script of this episode word for word.",
            "one without its sentence" to
                "e3.bind.toml:18 Either every option of this question names a sentence with against(...), or none does.",
            "not a paper" to
                "e1.bind.toml:1 text(\"Friday\") cannot be laid. " +
                "A ground takes a pin(...), a file(...) or a message(...) that the script has.",
            "not a case" to
                "e1.bind.toml:1 Here a case has to stand, grounds(...) or lacks(...), and not pin(P02).",
            "nothing right" to
                "e1.bind.toml:1 No right option of this question stands on grounds(...), so nobody can make the case.",
        )

    /** Five messages of the first evening, after another paper. */
    private val more =
        listOf(
            "floor,08:41" to "The blue",
            "floor,08:42" to "Not me",
            "floor,08:43" to "Nor me",
            "olm,08:45" to "You were",
            "olm,08:46" to "I will",
        ).joinToString("") { (row, words) -> " | message($row,\\\"$words\\\")" }

    private val bad: Map<String, WrittenTitle> by lazy {
        mapOf(
            "nine papers" to first(SECOND_GROUND to "$SECOND_GROUND | pin(P04)$more"),
            "no such ground" to first("lacks(2)" to "lacks(3)"),
            "said twice" to first("lacks(2)" to "lacks(1)"),
            "a right option that lacks" to WrittenTitle().change(FIRST_STORY, "[x] No time" to "[ok] No time"),
            "never speaks" to first(SECOND_GROUND to "pin(P01) | pin(P02)"),
            "two that are right" to
                first("lacks(2)" to "grounds(pin(P01), pin(P03) | pin(P04))", "\"lacks(1)\"" to "")
                    .change(FIRST_STORY, "[x] No time" to "[ok] No time"),
            "a wrong one that takes the right papers" to
                first("lacks(2)" to "grounds(pin(P01), pin(P03) | pin(P04))"),
            "only one of the two is sure" to
                heardOnOneRoad("pin(P08) | pin(P09)" to "2 of (pin(P08) | pin(P09) | pin(P11))"),
            "on one road only" to heardOnOneRoad("pin(P08) | pin(P09)" to "pin(P09)"),
            "others said it before" to
                first(SECOND_GROUND to "message(olm,08:58,\\\"Keep the sheet\\\")")
                    .change(FIRST_STORY, "Wick: Nor me." to "Wick: Keep the sheet. I have to answer upstairs."),
            "comes later" to first(SECOND_GROUND to "pin(P05)"),
            "left lying" to
                first(SECOND_GROUND to "pin(P02)", "\"lacks(2)\"]" to "\"lacks(2)\"]\n${offered("P02")}"),
            "not sealed" to withSentences(),
            "a sentence nobody wrote" to
                withSentences("(\"He took it for himself" to "(\"He gave it back", "*" to "pin(P07)"),
            "one without its sentence" to withSentences("against(other, grounds(*))" to "grounds(pin(P07))"),
            "not a paper" to first(SECOND_GROUND to "text(\\\"Friday\\\")"),
            "not a case" to first("lacks(2)" to "pin(P02)"),
            "nothing right" to first("\"grounds(pin(P01), $SECOND_GROUND)\"" to ""),
        )
    }

    private companion object {
        const val NONE = 0
        const val ONE = 1
        const val TWO = 2
        const val THREE = 3
    }
}
