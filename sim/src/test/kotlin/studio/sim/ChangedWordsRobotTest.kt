package studio.sim

import org.junit.Rule
import org.junit.rules.TemporaryFolder
import studio.engine.vm.Block
import studio.engine.vm.Vm
import studio.engine.world.World
import studio.kernel.ProblemCode
import studio.kernel.Rng
import studio.script.compiler.checkSeason
import studio.script.compiler.read.ManifestReader
import studio.testkit.Fixtures
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull

/**
 * The compiler says from the script who cannot answer a question for the words from before a change. Here somebody who keeps
 * nothing goes every road of the same evening on the engine, and both must find the same.
 */
@Suppress("MagicNumber")
internal class ChangedWordsRobotTest {
    @get:Rule
    val temp = TemporaryFolder()

    @Test
    fun theCheckAgreesWithWhoeverKeepsNothing() {
        val stuck =
            listOf(
                evening("$KEYS\n$CHANGE\n$ASK"),
                evening("$KEYS\n$DELETE\n$ASK", at = "event(\"This message was deleted\")"),
                evening("$FORK\n$KEYS\n% IF STAY | He stays\n$CHANGE\n% END\n$ASK"),
                evening("$FORK\n$KEYS\n$CHANGE\n% IF STAY | He stays\n19:30 Rasmus: Ask Tove.\n% END\n$ASK", OTHER),
            )
        val fair =
            listOf(
                evening("$KEYS\n$ASK\n$CHANGE"),
                evening("$KEYS\n$LONGER\n$ASK"),
                evening("$KEYS\n19:30 Rasmus: Ask Tove.\n$CHANGE\n$ASK", OTHER),
                evening("$FORK\n% IF STAY | He stays\n$KEYS\n$ASK\n$CHANGE\n% END"),
            )
        assertEquals(List(stuck.size) { true to true }, stuck, "The compiler, and the robot on some road")
        assertEquals(List(fair.size) { false to false }, fair)
    }

    /** Whether the compiler warns, and whether some road leads the robot to a question without a right answer. */
    private fun evening(
        script: String,
        other: String = "",
        at: String = "event(\"Rasmus changed it to\")",
    ): Pair<Boolean, Boolean> {
        val root = temp.newFolder()
        Fixtures
            .repoRoot()
            .resolve("titles/_fixtures/p63")
            .toFile()
            .copyRecursively(root, overwrite = true)
        val season = root.resolve("seasons/s1")
        for ((day, lines) in listOf(script, "08:00 Rasmus: Hello.").withIndex()) {
            val head = "= EP ${day + 1} | Day | 0${day + 7} Mar 2031 | Keys."
            season.resolve("e${day + 1}.story").writeText("$head\n@ Rasmus\n$lines\n! He goes home.\n")
        }
        val rows = "[[edit]]\nat = '$at'\nof = 'message(rasmus, \"They are\")'\n"
        season.resolve("e1.bind.toml").writeText("$rows$TOOL$other]\n")
        season.resolve("e2.bind.toml").writeText("")
        val source = assertNotNull(ManifestReader.read(root.toPath()).getOrNull())
        val told = checkSeason(source, source.manifest.seasons.single()).problems
        val emitted = EmittedTitle(root.toPath(), temp.newFolder().toPath()).inputs
        val pack = emitted.episodes.first()
        val open = ArrayDeque(listOf(Vm.run(pack, World.start(emitted.title, pack))))
        var lost = false
        while (open.isNotEmpty()) {
            val step = open.removeFirst()
            assertNotEquals(Block.Faulted, step.block)
            val moves = VmMoves.valid(pack, step, Rng(1L))
            lost = lost || (step.block is Block.NeedsChoice && moves.none { it.right == true })
            val next = moves.filterNot { it.repeatsAMiss(step) }
            next.mapNotNullTo(open) { Vm.apply(pack, step.world, it.input).getOrNull() }
        }
        return told.any { it.code == ProblemCode.STORY_ANSWER_CHANGED } to lost
    }

    private companion object {
        const val KEYS = "19:10 Rasmus: They are on the hook."
        const val CHANGE = "* Rasmus changed it to \"I never saw the hook.\""
        const val LONGER = "* Rasmus changed it to \"They are on the hook. The brass one.\""
        const val DELETE = "* This message was deleted"
        const val FORK =
            "? Reply\n- [ok] Say: \"Stay.\" => Rasmus: \"All right.\" {STAY}\n" +
                "- [ok] Say: \"Go.\" => Rasmus: \"Fine.\""
        const val ASK =
            "19:40 Rasmus: Well?\n? Show him.\n- [ok] That => Rasmus: \"Yes.\"\n" +
                "- [x] This => Rasmus: \"No.\""
        const val OTHER = ", 'message(rasmus, \"Ask Tove\")'"
        const val TOOL =
            "[[choice]]\nat = \"Show him\"\npresent = \"tool\"\ntool = \"search\"\n[[choice.option]]\nat = \"That\"\n" +
                "targets = ['message(rasmus, \"They are\")'"
    }
}
