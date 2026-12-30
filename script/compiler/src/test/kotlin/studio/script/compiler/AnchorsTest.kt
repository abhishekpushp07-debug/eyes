package studio.script.compiler

import studio.kernel.PinId
import studio.kernel.ProblemCode
import studio.kernel.SourceRef
import studio.script.compiler.ast.Item
import studio.script.compiler.bind.AnchorRef
import studio.script.compiler.bind.Anchors
import studio.script.compiler.bind.BindingBlock
import studio.script.compiler.bind.BindingFile
import studio.script.compiler.resolve.Context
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
    @Suppress("MagicNumber")
    fun nthDistinguishesIdenticalQuestionsOnly() {
        val tree = firstAnchors.tree
        for ((number, line, next) in listOf(Triple(3, 75, 82), Triple(5, 239, 253))) {
            val episode = tree.episodes.single { it.number == number }
            val anchors = Anchors(tree, episode)
            val question = anchors.items.filterIsInstance<Item.Choice>().single { it.ref.line == line }
            val thread = assertIs<Context.InThread>(tree.resolved.contexts.getValue(question.ref))
            val start = "at=\"${question.prompt.take(10)}\"\nthread=\"${thread.id}\""
            val ambiguous = anchors.choice(block("choice", start)).problemsOrEmpty().single()
            assertEquals(ProblemCode.BIND_ANCHOR_AMBIGUOUS, ambiguous.code)
            val second = anchors.choice(block("choice", "$start\nnth=2"))
            assertEquals(next, assertNotNull(second.getOrNull()).ref.line)
            val outOfRange = anchors.choice(block("choice", "$start\nnth=3"))
            assertEquals(ProblemCode.BIND_INVALID, outOfRange.problemsOrEmpty().single().code)
        }
        val different = firstAnchors.choice(block("choice", "at='Swipe on'\nnth=2"))
        assertEquals(ProblemCode.BIND_ANCHOR_AMBIGUOUS, different.problemsOrEmpty().single().code)
    }

    /** STORY_ROAD_CLOCK asks for a minute in front of a line. Whoever adds it must not lose what points there. */
    @Test
    @Suppress("MagicNumber")
    fun anEventIsFoundByItsWordsWithAMinuteInFrontOrWithout() {
        val script = "= EP 1 | One | 1 Jan 2028 | Test\n@ Desk\n* 10:07 · The bench rises\n* The clerk rises\n"
        val root = firstAnchors.tree

        fun line(
            text: String,
            anchor: String,
        ): Int? {
            val ast = assertNotNull(AstFixture.parse(text).getOrNull())
            val anchors = Anchors(root, root.episodes.first().copy(ast = ast))
            return anchors
                .at("event(\"$anchor\")", SourceRef("e1.bind.toml", 1))
                .getOrNull()
                ?.ref
                ?.line
        }
        assertEquals(
            listOf(3, 3, 4, null),
            listOf("The bench", "10:07 · The", "The clerk", "Nobody").map { line(script, it) },
        )
        assertEquals(4, line("$script* 10:09 · The clerk rises\n", "The clerk"), "The words as they stand come first")
        assertEquals(null, line("$script* 10:09 · The bench rises\n", "The bench"), "Two such lines need more words")
    }

    @Test
    fun nthPrefersExactPromptsToLongerPrefixes() {
        val text =
            """
            = EP 1 | One | 1 Jan 2028 | Test
            @ Desk
            ? Pick
            - [ok] Yes
            ? Pick a shelf
            - [ok] Yes
            ? Pick
            - [ok] Yes
            ! Done
            """.trimIndent()
        val ast = assertNotNull(AstFixture.parse(text).getOrNull())
        val root = firstAnchors.tree
        val anchors = Anchors(root, root.episodes.first().copy(ast = ast))
        val second = assertNotNull(anchors.choice(block("choice", "at='Pick'\nnth=2")).getOrNull())
        val expected = ast.items.filterIsInstance<Item.Choice>().last()
        assertEquals(expected.ref, second.ref)
    }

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
