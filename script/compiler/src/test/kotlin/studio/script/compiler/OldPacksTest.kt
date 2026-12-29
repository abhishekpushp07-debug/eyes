package studio.script.compiler

import org.junit.Test
import studio.kernel.Hash
import studio.script.compiler.emit.Emitter
import kotlin.test.assertEquals

/**
 * A title that writes no call, no deadline and no second phone compiles to the bytes it always had. Whoever changes a
 * script, a cast or the form of a pack changes a line of old-packs.sha256 with it, and says in the commit why.
 */
internal class OldPacksTest {
    @Test
    fun everyOldPackKeepsItsBytes() {
        val now =
            listOf("demo-two", "tareekh", "_fixtures/mini").flatMap { title ->
                val files = Emitter.prepare(storySource(title), CompileOptions()).files
                files.toSortedMap().filterKeys { it.endsWith(".pack") }.map { (name, bytes) ->
                    "${Hash.sha256(bytes).hex}  ${title.substringAfter('/')}/$name"
                }
            }
        val kept = checkNotNull(javaClass.getResource("/old-packs.sha256")).readText().trimEnd()
        assertEquals(kept, now.joinToString("\n"))
    }
}
