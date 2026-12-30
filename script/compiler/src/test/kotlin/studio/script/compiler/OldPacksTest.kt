package studio.script.compiler

import org.junit.Test
import studio.kernel.Hash
import studio.script.compiler.emit.Emitter
import studio.script.compiler.read.TitleSource
import studio.script.compiler.read.TitleWalker
import java.nio.file.Files
import kotlin.io.path.invariantSeparatorsPathString
import kotlin.test.assertEquals

/**
 * A title that writes no call, no deadline and no second phone compiles to the bytes it always had, as long as nobody
 * writes on it. The mini title is always compared. Whoever changes it, or the form of a pack, changes old-packs.sha256
 * in the same commit and says why.
 */
internal class OldPacksTest {
    private val kept =
        checkNotNull(javaClass.getResource("/old-packs.sha256")).readText().trimEnd().lines().groupBy {
            it.substringAfter("  ").substringBefore('/')
        }

    @Test
    fun aTitleThatNobodyWroteOnKeepsItsBytes() {
        for (title in listOf("tareekh", "demo-two")) {
            val source = storySource(title)
            val lines = kept.getValue(title)
            val sources = "${source.digest()}  $title/sources"
            if (sources == lines.first()) {
                assertEquals(lines.drop(ONE), source.packs(title))
            } else {
                System.out.appendLine("The story of $title has grown, its packs are not compared. Now: $sources")
            }
        }
    }

    @Test
    fun theMiniTitleIsAlwaysCompared() {
        assertEquals(kept.getValue("mini"), storySource("_fixtures/mini").packs("mini"))
    }

    private fun TitleSource.packs(title: String): List<String> {
        val files = Emitter.prepare(this, CompileOptions()).files.toSortedMap()
        return files.filterKeys { it.endsWith(".pack") }.map { (name, bytes) ->
            "${Hash.sha256(bytes).hex}  $title/$name"
        }
    }

    /** Everything that goes into the packs of this title, with its names. */
    private fun TitleSource.digest(): String {
        val files = TitleWalker.files(titleDir).associateBy { titleDir.relativize(it).invariantSeparatorsPathString }
        val lines = files.toSortedMap().map { (name, file) -> "$name ${Hash.sha256(Files.readAllBytes(file)).hex}" }
        return Hash.sha256(lines.joinToString("\n").encodeToByteArray()).hex
    }

    private companion object {
        const val ONE = 1
    }
}
