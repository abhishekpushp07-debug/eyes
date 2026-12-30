package studio.desk

import studio.sim.DeskBook
import java.nio.file.Path
import kotlin.test.assertNotNull

/** A hand at the desk of a [MiniCopy] that sends what the page sends. */
@Suppress("MagicNumber")
internal class PenHand(
    home: Path,
) {
    val mini = MiniCopy(home)

    /** Opened by the first who asks, so that a test can change the title before. */
    val desk: DeskClient by lazy { DeskClient(book()) }

    /** The title as anybody finds it in its folder now. */
    fun book(): DeskBook = assertNotNull(DeskBook.open(mini.folder, 1).getOrNull())

    /** Stands on the question, picks its answer and touches something for it. */
    fun touch(
        question: String,
        answer: String,
        on: String,
        more: String = "",
    ): DeskView {
        desk.hand("go/${mini.line(question).dec()}")
        return desk.hand("point", """{"answer":${mini.line(answer)},"on":$on$more}""")
    }
}

/** A place on a picture. The usual one is the hatch in the photograph of the gate. */
internal fun box(
    name: String = "Hatch 104",
    corners: String = "[[0.1,0.18],[0.38,0.57]]",
    picture: String = "return-gate",
): String = """{"type":"place","picture":"$picture","corners":$corners,"name":"$name"}"""

/** What the studio says to the last touch: the words it would write, and why not. */
internal fun DeskView.words(): Pair<List<String>, String> =
    assertNotNull(lines.pen.draft).let {
        it.words to it.refusal
    }
