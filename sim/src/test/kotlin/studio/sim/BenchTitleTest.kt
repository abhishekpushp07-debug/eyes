package studio.sim

import kotlinx.serialization.json.JsonPrimitive
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import studio.engine.world.Carry
import studio.kernel.Outcome
import studio.kernel.Problem
import studio.kernel.ProblemCode
import studio.script.compiler.emit.Emitter
import studio.script.compiler.read.ManifestReader
import studio.script.model.ir.Body
import studio.script.model.ir.ChoiceResult
import studio.script.model.ir.Op
import studio.script.model.ir.Target
import studio.script.model.story.SoundTable
import studio.testkit.Fixtures
import java.nio.file.Files
import java.nio.file.Path
import kotlin.io.path.readBytes
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** The title of Phase 62 can be played on every road, with its three benches and without any binding at all. */
internal class BenchTitleTest {
    @get:Rule val output = TemporaryFolder()
    private val folder = Fixtures.repoRoot().resolve("titles/_fixtures/p62")

    @Test
    fun withItsBenchesItCompilesCleanAndEveryRoadEnds() {
        val (title, findings) = compile(folder)
        // The last question has no tape to point at and is asked in words, which only a release minds.
        assertEquals(listOf(ProblemCode.STORY_NEED_OPEN to IN_WORDS), findings.map { it.code to it.ref?.line })
        val pack = title.episodes.single()
        assertEquals(listOf("porch", "stair", "attic"), SoundTable.of(pack).benches.map { it.note.value })
        val asked = pack.ops.indices.filter { pack.ops[it] is Op.Ask }
        val forms = asked.map { (pack.direction["choice.$it"]?.get("form") as? JsonPrimitive)?.content }
        assertEquals(listOf("moment", "moment", "side", "clock", "rooms", null), forms)
        plays(title)
    }

    /** The phone opens nothing that is not on this list, so a file that is left out would be a silent or a blind bench. */
    @Test
    fun everyFileBehindABenchIsInThePackUnderItsDigest() {
        val packs = output.newFolder().toPath()
        val (title, _) = compile(folder, packs)
        val benches = SoundTable.of(title.episodes.single()).benches
        val shipped = benches.flatMap { bench -> bench.layers.map { it.picture } + bench.file + bench.note }
        assertEquals(FILES, shipped.size)
        for (file in shipped) {
            val digest = assertNotNull(title.title.assets[file.value], file.value)
            val written =
                folder
                    .resolve("assets")
                    .toFile()
                    .walk()
                    .single { it.nameWithoutExtension == file.value }
            val packed = packs.resolve("p62/assets/$digest").readBytes()
            assertContentEquals(written.readBytes(), packed, file.value)
        }
    }

    /** Who counts the seconds or knows the bell from the chat must not find another length or another hour on the bench. */
    @Test
    fun theChatSaysTheSameLengthsAndTheSameHourAsTheBench() {
        val pack = compile(folder).first.episodes.single()
        val sound = SoundTable.of(pack)
        val said = pack.ops.mapNotNull { (it as? Op.Say)?.body }
        val notes = said.filterIsInstance<Body.Media>().associate { it.assets.single() to it.seconds }
        assertEquals(sound.benches.associate { it.note to (it.lengthMs / SECOND).toInt() }, notes)
        val hour = sound.hours.single()
        val source = assertIs<Target.Message>(hour.source).fragment
        val told = said.filterIsInstance<Body.Text>().single { source in it.text }
        assertTrue(hour.clock.format().replace('.', ':') in told.text, told.text)
    }

    /** He can know who speaks before he hears it, no word for a sound names anybody, and the name he says decides the end. */
    @Test
    fun everyNoteBelongsToSomebodyAndTheLastNameChangesTheEnd() {
        val (title, _) = compile(folder)
        val pack = title.episodes.single()
        val said = pack.ops.mapNotNull { (it as? Op.Say)?.body }
        val people =
            title.title.cast.contacts
                .map { it.name }
        val speaks =
            said.zipWithNext().filter { (_, note) -> note is Body.Media }.map { (before, _) ->
                people.single { it in assertIs<Body.Text>(before).text }
            }
        val asked = pack.interactions.last()
        assertEquals(speaks, asked.options.map { it.label.substringBefore(',') })
        val marks = SoundTable.of(pack).benches.flatMap { it.marks }
        assertEquals(emptyList(), marks.filter { mark -> people.any { it in mark.text } })
        val right = asked.options.single { it.result == ChoiceResult.RIGHT }
        val ends = pack.ops.filterIsInstance<Op.JumpUnless>().map { it.expr }
        assertEquals(listOf(true, false), ends.map { it.holds(right.flags.toSet()) })
        assertEquals(listOf(false, true), ends.map { it.holds(emptySet()) })
        val named = pack.ops.dropWhile { it !is Op.JumpUnless }.firstNotNullOf { (it as? Op.Say)?.body as? Body.Text }
        assertTrue(right.label.substringBefore(',') in named.text, named.text)
    }

    @Test
    fun withoutItsBindingsItIsTheSameStoryInQuestionsOfWords() {
        val bare = output.newFolder("bare").toPath()
        for (name in listOf("title.toml", "cast.toml", "seasons/s1/e1.story")) {
            Files.createDirectories(bare.resolve(name).parent)
            Files.copy(folder.resolve(name), bare.resolve(name))
        }
        val (title, findings) = compile(bare)
        assertEquals(listOf(ProblemCode.STORY_NEED_OPEN), findings.map { it.code })
        assertFalse("sound" in title.episodes.single().direction)
        plays(title)
    }

    private fun compile(
        folder: Path,
        out: Path = output.newFolder().toPath(),
    ): Pair<CompiledInputs, List<Problem>> {
        val source = assertNotNull(ManifestReader.read(folder).getOrNull())
        val result = Emitter.emit(source, out)
        val packs = assertIs<Outcome.Ok<Path>>(result, result.problemsOrEmpty().joinToString("\n"))
        return assertNotNull(CompiledInputs.read(packs.value).getOrNull()) to result.problemsOrEmpty()
    }

    private fun plays(title: CompiledInputs) {
        val routes = MiniRoutes(title.title, title.episodes.single())
        routes.explore(Carry())
        assertEquals(setOf(Stop.ENDED), routes.stops)
        assertTrue(routes.report().full)
    }

    private companion object {
        /** Three pictures, the layers and the plain note of each recording. */
        const val FILES = 15
        const val IN_WORDS = 32
        const val SECOND = 1_000L
    }
}
