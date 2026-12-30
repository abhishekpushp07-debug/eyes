package studio.script.compiler

import org.junit.Test
import studio.kernel.PinId
import studio.kernel.SourceRef
import studio.script.compiler.bind.TargetHeads
import studio.script.compiler.emit.Emitter
import studio.script.compiler.emit.PreparedTitle
import studio.script.compiler.read.ManifestReader
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Op
import studio.script.model.ir.Target
import studio.script.model.pack.PackCodec
import studio.script.model.pack.TitlePack
import studio.testkit.Fixtures
import java.nio.file.Path
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Answers that are nearly right, and the packs that the right ones make. */
class HostileTargetsTest {
    private val ref = SourceRef("a.toml", ONE)

    @Test
    fun everyNearlyRightAnswerIsRefusedWithAForm() {
        val lines = Fixtures.read("$FIXTURES/hostile-targets.txt").lines().filter(String::isNotEmpty)
        assertTrue(lines.size > MANY)
        val taken = lines.filter { headsScope.target(it, ref) != null }
        assertEquals(emptyList(), taken, "these were read as answers")
        val examples = TargetHeads.all.values.map { it.example }
        for (raw in lines) {
            val advice = headsScope.advice(raw)
            assertTrue(examples.any(advice::contains), "$raw: $advice")
        }
    }

    /** The clues of `[pin P01 ~]` are the answer where the binding file names none. The place in the list is not. */
    @Test
    fun anOptionWithCluesAsksForThem() {
        val source = storySource("_fixtures/mini")
        val season = checkSeason(source, source.manifest.seasons.single())
        val pack = season.episodes.first().pack
        val asked = pack.interactions.single { it.prompt == "Show the link to the hatch." }
        assertEquals(
            listOf("P03", "P01", "P02").map { listOf(Target.Pin(PinId(it))) },
            asked.options.map { it.targets },
        )
        assertTrue(pack.ops.any { it is Op.Ask })
    }

    /**
     * What the player's phone reads, by the hash of its words, so that nothing changes a pack by accident. The hash of the
     * structure guards old saves. If a change was meant, put the lines of the failure into the file and say so in the commit.
     */
    @Test
    fun theFixturePacksAreTheOnesWeKnow() {
        val now = titles().flatMap { (name, title) -> title.hashes().map { "$name $it" } }
        assertEquals(Fixtures.read("$FIXTURES/pack-hashes.txt").trim(), now.joinToString("\n"))
    }

    private fun titles(): List<Pair<String, PreparedTitle>> =
        NAMES.map { name ->
            val root: Path = Fixtures.repoRoot().resolve("titles/_fixtures/$name")
            val source = assertNotNull(ManifestReader.read(root).getOrNull(), name)
            val title = Emitter.prepare(source, CompileOptions())
            assertTrue(title.files.isNotEmpty(), "$name: ${title.compilation.problems}")
            name to title
        }

    private fun PreparedTitle.hashes(): List<String> =
        files.toSortedMap().map { (file, bytes) ->
            if (file == "title.pack") {
                "$file ${assertNotNull(TitlePack.decode(bytes).getOrNull()).contentHash}"
            } else {
                val pack: EpisodePack = assertNotNull(PackCodec.V1.decode(bytes).getOrNull())
                "$file ${pack.header.contentHash} ${pack.header.structureHash}"
            }
        }

    @Test
    fun aRefusalOfAKnownWordShowsItsOwnForm() {
        assertNull(headsScope.target("moment(clip)", ref))
        assertContains(headsScope.advice("moment(clip)"), TargetHeads.all.getValue("moment").example)
    }

    private companion object {
        const val FIXTURES = "script/compiler/src/test/fixtures"
        const val MANY = 100
        const val ONE = 1
        val NAMES = listOf("big", "heads", "mini", "three")
    }
}
