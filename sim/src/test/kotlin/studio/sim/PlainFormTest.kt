package studio.sim

import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import studio.engine.query.interactionView
import studio.engine.vm.Block
import studio.engine.vm.Step
import studio.engine.world.World
import studio.kernel.Rng
import studio.kernel.Severity
import studio.script.compiler.CompileOptions
import studio.script.compiler.emit.Emitter
import studio.script.compiler.lower.LoweredEpisode
import studio.script.compiler.read.ManifestReader
import studio.script.model.pack.PackCodec
import studio.script.model.pack.TitlePack
import studio.testkit.Fixtures
import java.nio.file.Files
import java.nio.file.Path
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** The largest episode with a question for every tool that nobody has built yet. It plays as text and never stops. */
internal class PlainFormTest {
    @get:Rule val temporary = TemporaryFolder()

    /** The list of the platform itself, so that a new tool is tried here on the day it is planned. */
    private val waiting: List<String> by lazy {
        val list = assertNotNull(javaClass.getResourceAsStream("/abilities.tsv"))
        val rows = list.bufferedReader().readLines().map { it.split('\t') }
        rows.filter { it.first() == "PROMPT" && it[STATE].toIntOrNull() != null }.map { it[NAME] }
    }

    @Test
    fun everyNewPromptUnmetLeavesNoStuckState() {
        val (title, episode) = compiled(bound = false)
        val asked = episode.pack.interactions.filter { it.tool in waiting }
        assertEquals(waiting.toSet(), asked.mapNotNull { it.tool }.toSet())
        val result = Playtest(title, listOf(episode), emptyList()).run(RUNS, SEED)
        assertEquals(SimSummary(ONE, RUNS, NONE, NONE), result.summary(SimRequest("big", RUNS, SEED, null)))
        assertEquals(asked.size, answered(title, episode))
    }

    /** A question may be bound before its phase. No hand can use the tool, so its answers lie open all the same. */
    @Test
    fun oneThatIsBoundBeforeItsPhaseCanBeAnsweredToo() {
        val (title, episode) = compiled(bound = true)
        val asked = episode.pack.interactions.filter { it.tool in waiting }
        assertTrue(asked.any { it.tool == "film" })
        assertEquals(asked.size, answered(title, episode))
    }

    /** Plays the right answers and counts the new questions whose answers the player could read as a list. */
    private fun answered(
        title: TitlePack,
        episode: LoweredEpisode,
    ): Int {
        val pack = episode.pack
        val seen = mutableSetOf<Int>()
        val look = { step: Step ->
            val index = (step.block as? Block.NeedsChoice)?.interaction
            if (index != null && pack.interactions[index].tool in waiting) {
                val shown = assertNotNull(step.world.interactionView(pack, index)).options
                assertEquals(pack.interactions[index].options.size, shown.size, "question $index hides its answers")
                seen.add(index)
            }
        }
        val run = VmRun(pack, observe = { look(it) }).play(World.start(title, pack), FirstRight(), Rng(SEED))
        assertEquals(Stop.ENDED, run.stop)
        return seen.size
    }

    private fun compiled(bound: Boolean): Pair<TitlePack, LoweredEpisode> {
        val root = title(bound)
        val made = Emitter.prepare(assertNotNull(ManifestReader.read(root).getOrNull()), CompileOptions())
        assertEquals(emptyList(), made.compilation.problems.filter { it.severity == Severity.ERROR })
        val lowered =
            made.seasons
                .single()
                .episodes
                .single()
        val pack = assertNotNull(PackCodec.V1.decode(made.files.getValue("s1/e01.pack")).getOrNull())
        val title = assertNotNull(TitlePack.decode(made.files.getValue("title.pack")).getOrNull())
        return title to LoweredEpisode(pack, lowered.sources)
    }

    /** A copy of `big` whose tools are taken in turn from the new ones. */
    private fun title(bound: Boolean): Path {
        val root = temporary.newFolder().toPath()
        check(
            Fixtures
                .repoRoot()
                .resolve("titles/_fixtures/big")
                .toFile()
                .copyRecursively(root.toFile(), true),
        )
        val manifest = root.resolve("title.toml")
        val tools = waiting.joinToString(prefix = "tools = { ", postfix = " }") { "${it.uppercase()} = \"$it\"" }
        Files.writeString(manifest, Files.readString(manifest).replace(Regex("(?m)^tools = .*$"), tools))
        val script = root.resolve("seasons/s1/e1.story")
        var turn = NONE
        val lines =
            Files.readAllLines(script).map { line ->
                if (TOOL.containsMatchIn(line)) {
                    line.replace(TOOL, "? ${waiting[turn++ % waiting.size].uppercase()} · ")
                } else {
                    line
                }
            }
        Files.write(script, lines)
        val rows = if (bound) lines.indices.mapNotNull { binding(lines, it) } else emptyList()
        Files.writeString(root.resolve("seasons/s1/e1.bind.toml"), rows.joinToString("\n"))
        return root
    }

    /** The tools whose answers need no table of their own, each with an answer of its kind. */
    private fun binding(
        lines: List<String>,
        at: Int,
    ): String? {
        val tool =
            TOOL
                .find(lines[at])
                ?.groupValues
                ?.get(ONE)
                ?.lowercase() ?: return null
        val target: (Int) -> String =
            when (tool) {
                "film" -> { it -> "moment(hall, ${it.inc() * FRAMES})" }
                "leak" -> { it -> "contact(${PEOPLE[it]})" }
                "bench" -> { it -> "stretch(hall, ${it.inc() * FRAMES}, ${it.inc() * FRAMES + ONE})" }
                else -> return null
            }
        val options = lines.drop(at + ONE).takeWhile { it.startsWith("- [") }.map { it.substringAfter("] ") }
        val rows =
            options.mapIndexed { index, option ->
                "[[choice.option]]\nat = \"${option.substringBefore(" =>")}\"\ntargets = ['${target(index)}']\n"
            }
        return "[[choice]]\nat = \"${lines[at].removePrefix("? ")}\"\n" + rows.joinToString("")
    }

    private companion object {
        const val NONE = 0
        const val ONE = 1
        const val NAME = 1
        const val STATE = 2
        const val RUNS = 60
        const val SEED = 1L
        const val FRAMES = 100
        val TOOL = Regex("""^\? (\p{Lu}+) · """)
        val PEOPLE = listOf("nora", "pell", "dorn")
    }
}
