package studio.script.compiler.incremental

import Moment
import Shot
import StoryboardTask
import StoryboardView
import java.awt.image.BufferedImage
import java.io.File
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import org.junit.Rule
import org.junit.rules.TemporaryFolder
import studio.script.cli.CheckDraft
import studio.script.compiler.report.PaceReport
import studio.sim.route.Arrival
import studio.sim.route.ReachOnSave
import studio.sim.route.RouteFinder
import studio.sim.route.RoutePack
import studio.sim.route.RouteResult

// Scratch-only adapter. No compiler dependency on the CLI, simulation or build logic.
class DraftTimingTest {
    @get:Rule val temp = TemporaryFolder()

    @Test fun sixSyntheticOperations() {
        fun file(key: String) = temp.newFile(key).apply { writeText(key) }
        val manifest = file("m")
        val cast = file("c")
        val episodes = (1..6).map { EpisodeSource("$it", file("s$it"), file("b$it")) }
        fun compile(edited: Boolean) {
            val changed = mutableListOf<String>()
            val packs = CompileCache(File(temp.root, "packs"), "test").build(
                manifest, cast, episodes,
                compile = {
                    changed += it.id
                    CompiledEpisode(it.script.bytes() + it.bindings.bytes(), EpisodeSummary())
                },
                checkSeason = { assertEquals(episodes.size, it.size) },
            )
            val ids = episodes.map { it.id }
            assertEquals(if (edited) listOf("2") else ids, changed)
            assertEquals(ids, packs.keys.toList())
            for (id in ids) {
                val script = if (edited && id == "2") "r2" else "s$id"
                assertContentEquals("${script}b$id".encodeToByteArray(), packs.getValue(id), "episode $id")
            }
        }

        val lines = 1..64
        fun moves(i: Int) = if (i < lines.last) listOf(i + 1) else emptyList()
        val pack = RoutePack(
            listOf(1), emptyList(), { i -> Arrival(i, setOf(i)) }, ::moves, { _, i -> Arrival(i, setOf(i)) },
        )
        val sites = lines.map { ReachOnSave.Site(it, it, "open") }
        val input = object : CheckDraft.Inputs {
            override val episodes = (1..6).map { CheckDraft.Episode("s1", it, 1L..10L) }
            private val pass = listOf(CheckDraft.Finding(CheckDraft.Level.PASS, "ok"))
            override fun strictCompile() = pass
            override fun doctor() = pass
            override fun campaign(seasons: Int) = CheckDraft.Campaign(seasons, emptyList(), pass)
            override fun art() = pass
            override fun sound() = pass
            override fun text() = pass
            override fun normalRoutes(episode: CheckDraft.Episode) = listOf(PaceReport.Route(5, emptyList()))
            override fun skills() = pass
            override fun current() = true
        }
        val project = temp.root.toPath().toRealPath()
        val output = project.resolve("build/storyboard.html")
        val view = StoryboardView("en", "test", "test")
        val ns = timeTools(prepare = { if (it == Tool.INCREMENTAL) episodes[1].script.writeText("r2") }) { tool ->
            when (tool) {
                Tool.CLEAN -> compile(edited = false)
                Tool.INCREMENTAL -> compile(edited = true)
                Tool.ROUTE -> {
                    val route = RouteFinder.to(pack, lines.last, null)
                    check(route is RouteResult.Found)
                    assertEquals((2..64).toList(), route.inputs)
                }
                Tool.REACH -> {
                    val result = ReachOnSave().check(
                        sites, listOf(1), lines.last, { i -> ReachOnSave.Step(i, setOf(i)) },
                        ::moves, { _, i -> ReachOnSave.Step(i, setOf(i)) }, { true },
                    )
                    assertEquals(lines.toSet(), assertNotNull(result).reached)
                }
                Tool.CHECK -> {
                    val rows = mutableListOf<String>()
                    assertEquals(0, CheckDraft({ input }).run(listOf("fixture"), rows::add))
                    assertEquals(9, rows.size)
                }
                Tool.STORYBOARD -> {
                    StoryboardTask.write(project, output, lines.map { "x$it" }, view) {
                        Moment.entries.asSequence().mapIndexed { index, kind ->
                            Shot(kind, "k$index", index + 1) { BufferedImage(1, 1, BufferedImage.TYPE_INT_RGB) }
                        }
                    }
                    assertEquals(Moment.entries.size, output.toFile().readLines().count { "<figure>" in it })
                }
            }
        }
        println("Synthetic scratch JVM ${Runtime.version().feature()}, 2 logical CPUs, serial GC, tier 1")
        for ((tool, value) in ns) println("Synthetic $tool $value ns")
        enforce(Budget.BUILDER, ns)
    }
}
