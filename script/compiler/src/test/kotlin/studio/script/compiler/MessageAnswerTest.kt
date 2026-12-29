package studio.script.compiler

import org.junit.Rule
import org.junit.rules.TemporaryFolder
import studio.kernel.Fold
import studio.kernel.SourceRef
import studio.script.compiler.bind.Anchors
import studio.script.compiler.bind.TargetScope
import studio.script.compiler.read.ManifestReader
import studio.script.compiler.resolve.SeasonAssembler
import studio.script.model.ir.Op
import studio.script.model.ir.Phrase
import studio.script.model.ir.Target
import studio.script.model.ir.searchableText
import studio.testkit.Fixtures
import kotlin.io.path.readText
import kotlin.io.path.writeText
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** An answer that names a message holds words of its bubble, and nothing the writer only typed for the studio. */
@Suppress("MagicNumber")
class MessageAnswerTest {
    @get:Rule val temporary = TemporaryFolder()

    private val lines =
        listOf(
            "[2 photos] Both locks",
            "[forwarded] Do not come",
            "[forwarded: 3 messages] Read them all",
            "[voice note 0:41]",
            "[scan]",
            "मेरे पिता के पास ₹500 थे",
        )

    private val season by lazy {
        val root = temporary.newFolder()
        val mini = Fixtures.repoRoot().resolve("titles/_fixtures/mini").toFile()
        check(mini.copyRecursively(root, true))
        val script = root.toPath().resolve("seasons/s1/e1.story")
        val after = "23:50 Nell: Someone just returned the book we lost last year."
        script.writeText(script.readText().replace(after, lines.fold(after) { all, line -> "$all\n23:50 Nell: $line" }))
        checkNotNull(ManifestReader.read(root.toPath()).getOrNull())
    }

    private fun read(raw: String): Target? {
        val tree = SeasonAssembler.assemble(season, season.manifest.seasons.single())
        val anchors = Anchors(tree, tree.episodes.first())
        return TargetScope(anchors, bindingFile(""), tree.apps).target(raw, SourceRef("a.toml", 1))
    }

    private fun message(line: String) = """message(nell, 23.50, "$line")"""

    @Test
    fun everyMessageWithAMarkCanBeGivenAsAnAnswer() {
        val pack = checkSeason(season, season.manifest.seasons.single()).episodes.first().pack
        val bubbles = pack.ops.filterIsInstance<Op.Say>().map { Fold.normalize(it.body.searchableText()) }
        for (line in lines) {
            val words = assertIs<Target.Message>(assertNotNull(read(message(line)), line)).fragment
            assertTrue(words.isNotBlank() && bubbles.any { words in it }, "$line is asked for as '$words'")
        }
        assertEquals("do not come", assertIs<Target.Message>(read(message(lines[1]))).fragment)
    }

    @Test
    fun markedWordsAreReadWithTheirSigns() {
        val said = message(lines.last())
        for (words in listOf("पिता", "₹500", "₹500 थे")) assertIs<Phrase>(read("""phrase($said, "$words")"""), words)
        for (words in listOf("पति", "पित", "$500", "500 थ", " ")) assertNull(read("""phrase($said, "$words")"""), words)
        assertIs<Phrase>(read("""phrase(${message(lines.first())}, "both LOCKS")"""))
        assertNull(read("""phrase(${message(lines.first())}, "2 photos")"""))
    }
}
