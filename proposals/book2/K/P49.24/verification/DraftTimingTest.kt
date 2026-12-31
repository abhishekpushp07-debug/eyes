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
import studio.kernel.SeasonId
import studio.kernel.StoryDate
import studio.kernel.TitleId
import studio.script.cli.CheckDraft
import studio.script.cli.DiffSince
import studio.script.cli.RevisionInputs
import studio.script.cli.revisionCheck
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Op
import studio.script.model.ir.PackHeader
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
        val ids = episodes.map { it.id }
        val summaries = ids.associateWith { EpisodeSummary() }
        val cache = CompileCache(File(temp.root, "packs"), "test")
        val builds = mutableListOf<Map<String, WitnessedPack>>()
        fun matches(packs: Map<String, WitnessedPack>) = cache.matchesPlan(
            manifest, cast, episodes, packs.map { (id, result) -> id to result.witness.generation }, summaries,
        )
        fun compile(edited: Boolean) {
            val changed = mutableListOf<String>()
            val packs = cache.buildWithWitness(
                manifest, cast, episodes,
                compile = { source, generation ->
                    changed += source.id
                    val script = source.script.bytes()
                    val bytes = script + source.bindings.bytes()
                    val witness = OrderedWitness(generation, InputHashes.sha256(bytes).toHexString(), script)
                    CompiledEpisode(bytes, EpisodeSummary(), witness)
                },
                checkSeason = { assertEquals(summaries, it) },
            )
            assertEquals(if (edited) listOf("2") else ids, changed)
            assertEquals(ids, packs.keys.toList())
            assertEquals(true, matches(packs))
            if (edited) assertEquals(false, matches(builds.first()))
            for ((id, result) in packs) {
                val script = if (edited && id == "2") "r2" else "s$id"
                assertContentEquals("${script}b$id".encodeToByteArray(), result.pack, "episode $id")
                assertContentEquals(script.encodeToByteArray(), result.witness.bytes(), "witness $id")
                if (edited) {
                    val old = builds.first().getValue(id).witness
                    assertEquals(id == "2", old.generation != result.witness.generation)
                }
            }
            builds += packs
        }

        val baseline = Any()
        val current = Any()
        fun revision(index: Int, token: Any, tag: String? = null): DiffSince.Revision {
            val rows = builds[index].map { (id, output) ->
                val script = output.witness.bytes().decodeToString()
                val header = PackHeader(TitleId("fixture"), SeasonId("s1"), id.toInt(), "", StoryDate(2026, 1, 1), "")
                val ir = EpisodePack(header, listOf(Op.Narrate(listOf(script))), emptyList())
                DiffSince.Episode(ir, emptyMap(), DiffSince.Script("e$id", script))
            }
            return DiffSince.Revision(rows, emptyMap(), emptyMap(), token, tag)
        }

        val lines = 1..64
        fun moves(i: Int) = if (i < lines.last) listOf(i + 1) else emptyList()
        val pack = RoutePack(
            listOf(1), emptyList(), { i -> Arrival(i, setOf(i)) }, ::moves, { _, i -> Arrival(i, setOf(i)) },
        )
        val sites = lines.map { ReachOnSave.Site(it, it, "open") }
        var reads = 0
        val input = object : RevisionInputs {
            override val occurrence = current
            override fun resolve(tag: String): Pair<DiffSince.Revision, DiffSince.Revision> {
                assertEquals("r1", tag)
                reads++
                return revision(0, baseline, tag) to revision(1, current)
            }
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
            override fun current() = matches(builds.last())
        }
        val project = temp.root.toPath().toRealPath()
        val output = project.resolve("build/storyboard.html")
        val view = StoryboardView("en", "test", "test")
        val ns = timeTools(prepare = { tool ->
            if (tool == Tool.INCREMENTAL) {
                val source = episodes[1].script
                val time = source.lastModified()
                source.writeText("r2")
                check(source.setLastModified(time) && source.lastModified() == time)
            }
        }) { tool ->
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
                    val check = revisionCheck("r1", baseline, current) { input }
                    assertEquals(0, check.run(listOf("fixture"), rows::add))
                    assertEquals(1, reads)
                    assertEquals(8, rows.count { " | pass | " in it })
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
