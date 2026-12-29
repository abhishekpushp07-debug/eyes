package studio.script.compiler

import kotlinx.serialization.Serializable
import studio.kernel.FlagExpr
import studio.kernel.Outcome
import studio.kernel.Problem
import studio.kernel.ProblemCode
import studio.kernel.StoryDate
import studio.script.compiler.bind.Binder
import studio.script.compiler.bind.StoryTables
import studio.script.compiler.bind.WriterTable
import studio.script.compiler.lower.LoweredEpisode
import studio.script.compiler.lower.Lowering
import studio.script.compiler.read.ManifestReader
import studio.script.compiler.resolve.SeasonAssembler
import studio.script.model.ir.Op
import studio.script.model.ir.Target
import studio.script.model.story.StoryLine
import studio.script.model.story.StoryTable
import studio.script.model.story.WriterOnly
import studio.testkit.Fixtures
import java.nio.file.Files
import java.nio.file.Path
import kotlin.io.path.appendText
import kotlin.io.path.readLines
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull

internal enum class Mood { CALM, LOUD }

@Serializable
internal data class Stop(
    val at: StoryLine,
    val seconds: Int = 1,
)

@Serializable
@Suppress("LongParameterList")
internal data class Lamp(
    val id: String,
    val at: StoryLine,
    val moods: List<Mood> = emptyList(),
    val stops: List<Stop> = emptyList(),
    val names: Map<String, Double> = emptyMap(),
    @property:WriterOnly val truth: String = "",
) {
    init {
        require(stops.isEmpty() || stops.first() != stops.last()) { "A lamp has no stop or several" }
    }
}

@Serializable
internal data class Lamps(
    val lamp: List<Lamp> = emptyList(),
    val wires: Map<String, Target> = emptyMap(),
)

@Serializable
internal data class Glows(
    val glow: List<Lamp> = emptyList(),
)

@Suppress("MagicNumber")
internal class StoryTablesTest {
    private val copies = mutableListOf<Path>()
    private val lamps = StoryTable("lamps", Lamps.serializer())
    private val glows = StoryTable("glows", Glows.serializer(), picture = true)

    @AfterTest
    fun remove() {
        copies.forEach { it.toFile().deleteRecursively() }
    }

    private fun lower(rows: String): Outcome<LoweredEpisode> {
        val root = Files.createTempDirectory("story-tables").also(copies::add)
        check(
            Fixtures
                .repoRoot()
                .resolve("titles/_fixtures/mini")
                .toFile()
                .copyRecursively(root.toFile(), true),
        )
        val file = root.resolve("seasons/s1/e1.bind.toml")
        start = file.readLines().size
        file.appendText(rows)
        val source = assertNotNull(ManifestReader.read(root).getOrNull())
        val season = SeasonAssembler.assemble(source, source.manifest.seasons.single())
        val tree = Binder.bind(source, season, StoryTables(listOf(WriterTable(lamps), WriterTable(glows)), emptyList()))
        val broken = tree.problems.filter { it.code.name.startsWith("BIND_") }
        if (broken.isNotEmpty()) return Outcome.Err(broken)
        return Lowering.lower(source, tree, tree.episodes.first())
    }

    private var start = 0

    private fun faults(rows: String): List<Problem> = assertIs<Outcome.Err>(lower(rows)).problems

    @Test
    fun aRowReachesTheChecksWithItsLineAndThePackWithItsInstruction() {
        val rows =
            """
            [[lamp]]
            id = "desk"
            at = 'message(nell, 23.49, "Please")'
            moods = ["LOUD", "CALM"]
            names = { left = 1, right = 2.5 }
            truth = "It was never switched off."
            [[lamp.stops]]
            at = "pin(P01)"
            [[lamp.stops]]
            at = 'event("Reminder")'
            seconds = 4
            [[lamp]]
            id = "door"
            at = "Reply"
            """.trimIndent()
        val lowered = assertNotNull(lower(rows).getOrNull())
        val written = assertNotNull(lowered.tables.of(lamps))
        val (desk, door) = written.value.lamp
        assertEquals(start + 1, written.at("lamp[0]").line)
        assertEquals(start + 11, written.at("lamp[0].stops[1].seconds").line)
        assertEquals("It was never switched off.", desk.truth)
        assertIs<Op.Say>(lowered.pack.ops[desk.at.pc])
        assertIs<Op.Ask>(lowered.pack.ops[door.at.pc])
        assertIs<Op.Grant>(
            lowered.pack.ops[
                desk.stops
                    .first()
                    .at.pc,
            ],
        )
        assertEquals(listOf(1, 4), desk.stops.map { it.seconds })

        val pack = lowered.pack.withTables(lowered.tables.packed)
        assertEquals(listOf(desk.copy(truth = ""), door), lamps.of(pack)?.lamp)
        assertFalse("never switched" in pack.tables.toString())
        assertFalse("truth" in pack.tables.toString(), "a default must not travel")
    }

    @Test
    fun aTableCanNameAnythingAQuestionCanAskFor() {
        val good = lower("[wires]\nred = 'message(nell, 23.49, \"Please\")'\n")
        val red = assertNotNull(good.getOrNull()?.tables?.of(lamps)).value.wires.getValue("red")
        assertIs<Target.Message>(red)
        val packed = assertNotNull(good.getOrNull()).let { it.pack.withTables(it.tables.packed) }
        assertEquals(red, lamps.of(packed)?.wires?.get("red"))
        val fault = faults("[wires]\nred = 'message(nell, 23.49, \"Nobody\")'\n").single()
        assertEquals(start + 2, fault.ref?.line)
    }

    @Test
    fun pictureRowsStayOutsideTheHashThatProtectsSavedGames() {
        val plain = assertNotNull(lower("").getOrNull()).pack
        val row = "[[glow]]\nid = \"desk\"\nat = \"Reply\"\n"
        val pack = assertNotNull(lower(row).getOrNull()).pack
        assertEquals(plain.header.structureHash, pack.header.structureHash)
        assertEquals(
            "desk",
            glows
                .of(pack)
                ?.glow
                ?.single()
                ?.id,
        )
        assertEquals(null, glows.of(plain))
    }

    @Test
    fun everyFaultIsNamedAtItsOwnLine() {
        val rows =
            """
            [[lamp]]
            id = "desk"
            at = 'message(nell, 23.49, "Pleese")'
            mooods = ["LOUD"]
            [[lamp]]
            at = "Reply"
            moods = ["LOUD", "QUIET"]
            [[lamp.stops]]
            at = "pin(P01)"
            seconds = "4"
            """.trimIndent()
        val faults = faults(rows).associate { checkNotNull(it.ref).line - start to it }
        assertEquals(setOf(3, 4, 5, 7, 10), faults.keys)
        assertEquals(ProblemCode.BIND_ANCHOR_NOT_FOUND, faults.getValue(3).code)
        assertContains(faults.getValue(4).message, "Did you mean 'moods'?")
        assertContains(faults.getValue(5).message, "Missing 'id'")
        assertContains(faults.getValue(7).message, "one of CALM, LOUD")
        assertContains(faults.getValue(10).message, "a whole number")
    }

    @Test
    fun aRuleOfTheTypeAndASecondRowWithTheSameIdAreFaultsOfTheWriter() {
        val single = "[[lamp]]\nid = \"desk\"\nat = \"Reply\"\n[[lamp.stops]]\nat = \"Reply\"\n"
        assertContains(faults(single).single().message, "A lamp has no stop or several")
        val twice = "[[lamp]]\nid = \"desk\"\nat = \"Reply\"\n".repeat(2)
        val fault = faults(twice).single()
        assertEquals(ProblemCode.BIND_DUPLICATE_KEY to start + 4, fault.code to fault.ref?.line)
    }

    @Test
    fun aTableNobodyRegisteredIsStillRefused() {
        assertContains(faults("[[lampp]]\nid = \"desk\"\n").first().message, "lampp")
    }
}
