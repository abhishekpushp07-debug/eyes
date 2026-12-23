package studio.script.compiler

import studio.kernel.PinId
import studio.kernel.ProblemCode
import studio.script.compiler.ast.Item
import studio.script.compiler.bind.AnchorRef
import studio.script.compiler.bind.Anchors
import studio.script.compiler.bind.BindingBlock
import studio.script.compiler.bind.BindingFile
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull

internal val firstAnchors by lazy { storyTree(storySource()).let { Anchors(it, it.episodes.first()) } }

internal fun bindingFile(text: String): BindingFile {
    val path = Files.createTempFile("episode", ".bind.toml")
    return try {
        Files.writeString(path, text)
        assertNotNull(BindingFile.read(path).getOrNull())
    } finally {
        Files.deleteIfExists(path)
    }
}

internal fun block(
    name: String,
    text: String,
): BindingBlock = bindingFile("[[$name]]\n$text").blocks(name).single()

internal class AnchorsTest {
    @Test
    fun matchesOnlyOneAndExplainsOtherCases() {
        val anchors = firstAnchors
        assertIs<Item.Choice>(anchors.resolve(AnchorRef.Choice("Scroll to his chat?")).getOrNull())
        assertIs<Item.Message>(anchors.resolve(AnchorRef.Message("maa", "06.41", "[photo]")).getOrNull())
        assertIs<Item.Pin>(anchors.resolve(AnchorRef.Pin(PinId("P03"))).getOrNull())
        val ambiguous = anchors.resolve(AnchorRef.Choice("Reply")).problemsOrEmpty().single()
        assertEquals(ProblemCode.BIND_ANCHOR_AMBIGUOUS, ambiguous.code)
        assertContains(ambiguous.message, "line 150")
        assertContains(ambiguous.message, "line 280")
        val miss = anchors.resolve(AnchorRef.Choice("Scrol to his chat?")).problemsOrEmpty().single()
        assertEquals(ProblemCode.BIND_ANCHOR_NOT_FOUND, miss.code)
        assertContains(miss.message, "Scroll to his chat?")
    }
}
