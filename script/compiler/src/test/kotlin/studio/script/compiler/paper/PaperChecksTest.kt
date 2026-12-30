package studio.script.compiler.paper

import studio.kernel.ProblemCode
import kotlin.math.sin
import kotlin.test.Test

/** Whether the sheets of one episode are fair to each other. */
@Suppress("MagicNumber") // Synthetic sheets.
internal class PaperChecksTest {
    private val bench = PaperBench()

    @Test
    fun onlyOnePieceMayCloseOnAnother() {
        val half = tear(1.0)
        val near = half.mapIndexed { at, tooth -> tooth + 0.015 * sin(at * 2.0) }
        val aside = List(half.size) { half[(it - 2).coerceAtLeast(0)] }
        val back = List(half.size) { half[(it + 2).coerceAtMost(half.lastIndex)] }
        val upper = torn("first", "bottom", half)
        val fair = upper + torn("second", "top", half)
        bench.assertSound(fair + torn("third", "top", tear(2.0)))
        bench.assertSound(upper + torn("second", "bottom", half), "Two upper halves never meet")
        bench.assertProblems(fair + torn("third", "top", half), ProblemCode.STORY_PAPER_FALSE_FIT, 5 to "third")
        for (stranger in listOf(near, aside, back)) {
            bench.assertProblems(
                upper + torn("second", "top", stranger),
                ProblemCode.STORY_PAPER_FALSE_FIT,
                3 to "second",
            )
        }
    }

    @Test
    fun traitsThatDifferAreNotDescribedAlike() {
        fun sheet(
            file: String,
            look: String,
            value: String,
        ) = "[papers.$file]\n[[papers.$file.features]]\nid = \"tail\"\nname = \"A\"\nlook = \"$look\"\n" +
            "value = \"$value\"\nplaces = [$PLACE]\n"
        val closed = sheet("first", "It closes", "loop")
        bench.assertProblems(
            closed + sheet("second", "it  closes", "open"),
            ProblemCode.BIND_PAPER_INVALID,
            8 to "tail",
        )
        bench.assertProblems(
            closed + sheet("second", "It curls", "loop"),
            ProblemCode.BIND_PAPER_INVALID,
            8 to "It curls",
        )
        bench.assertSound(closed + sheet("second", "It closes", "loop") + sheet("third", "It stays open", "open"))
    }

    @Test
    fun everyThingOnASheetHasAnIdOfItsOwn() {
        fun dent(
            id: String,
            sides: String,
        ) = "[[papers.first.relief.dents]]\nid = \"$id\"\ntext = \"Forty\"\nplace = $PLACE\nsides = $sides\n"
        val lamp = "[papers.first.relief]\nmap = \"a\"\nleft = \"b\"\ntop = \"c\"\nright = \"d\"\n"
        val ink =
            "[[papers.first.layers.layers]]\nid = \"ink\"\nkind = \"back\"\npicture = \"e\"\ntext = \"Paid\"\nplace = $PLACE\n"
        val machine = "[papers.first.machine]\nmargin = 14\n"
        val sheet = "[papers.first]\n$machine$lamp$ink"
        bench.assertSound(sheet + dent("sum", "[\"top\", \"left\"]"))
        bench.assertProblems(sheet + dent("ink", "[\"top\"]"), ProblemCode.BIND_PAPER_INVALID, 1 to "id ink")
        bench.assertProblems(
            sheet + dent("sum", "[\"top\", \"top\"]"),
            ProblemCode.BIND_PAPER_INVALID,
            1 to "side twice",
        )
    }

    /** On the page stands "The third page". */
    @Test
    fun aSpoiledLetterStandsOnItsPage() {
        val spoiled = "[papers.third]\n[papers.third.machine]\n"
        bench.assertSound(spoiled + "sinks = \"e\"\nworn = \"T\"")
        for (habit in listOf("sinks", "worn")) {
            bench.assertProblems("$spoiled$habit = \"E\"", ProblemCode.BIND_PAPER_INVALID, 1 to "\"E\"")
        }
    }

    @Test
    fun aFoldedLetterGoesIntoSomeEnvelope() {
        val letter = "[papers.first]\nfolds = { across = [0.5] }\n"
        val small = "[papers.second]\nsize = { width = 162, height = 114 }\nenvelope = true\n"
        val large = "[papers.third]\nsize = { width = 229, height = 162 }\nenvelope = true\n"
        bench.assertProblems(letter + small, ProblemCode.BIND_PAPER_INVALID, 1 to "210 by 149 mm")
        bench.assertSound(letter)
        bench.assertSound(letter + small + large)
    }

    private fun torn(
        file: String,
        side: String,
        teeth: List<Double>,
    ) = "[papers.$file]\ntorn = { side = \"$side\", teeth = $teeth }\n"
}
