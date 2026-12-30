package studio.script.compiler

import studio.kernel.Severity
import studio.kernel.SourceRef
import studio.kernel.ThreadId
import studio.script.compiler.ast.Item
import studio.script.compiler.bind.Anchors
import studio.script.compiler.bind.Binder
import studio.script.compiler.bind.TargetScope
import studio.script.compiler.resolve.Media
import studio.script.compiler.sem.StoryNote
import studio.script.model.ir.Body
import studio.script.model.ir.Op
import studio.script.model.ir.Presentation
import studio.script.model.ir.Target
import studio.testkit.Fixtures
import java.io.File
import java.nio.file.Files
import kotlin.io.path.ExperimentalPathApi
import kotlin.io.path.deleteRecursively
import kotlin.io.path.readBytes
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** The made-up episode that is as large as the largest chapter. Its size is the promise other phases measure on. */
internal class BigFixtureTest {
    private val root = Fixtures.repoRoot()
    private val source = storySource("_fixtures/big")
    private val tree = Binder.bind(source, storyTree(source))
    private val episode = tree.episodes.single()
    private val items = assertNotNull(episode.ast).items

    @Test
    fun theEpisodeKeepsItsSize() {
        // The words of a voice note are a message in the script and part of the note in the tree.
        val transcripts = episode.media.values.count { tags -> tags.media.any { it is Media.Voice } }
        assertEquals(MESSAGES, items.count { it is Item.Message } + transcripts)
        assertEquals(BLOCKS, items.count { it is Item.BranchOpen })
        assertEquals(FIRST_PHONE + CHANGES, episode.story.notes<StoryNote.Phone>().size)
        assertEquals(ENDINGS, items.count { it is Item.Notif })
        assertTrue(items.any { it is Item.Pin })
        assertEquals(emptyList(), tree.problems.filter { it.severity == Severity.ERROR })
        val whole = checkSeason(source, source.manifest.seasons.single()).problems
        assertEquals(emptyList(), whole.filter { it.severity == Severity.ERROR })
    }

    /** Three phones, and on each of them a conversation with Nora. The writer calls it by her name. */
    @Test
    fun aConversationKeepsItsPlainNameOnEveryPhone() {
        val scope = TargetScope(Anchors(tree, episode), bindingFile(""), tree.apps)

        fun read(raw: String) = scope.target(raw, SourceRef("a.toml", FIRST))
        val words = "\"List 8 was finished before the van came.\""
        val answer = assertIs<Target.Message>(read("message(nora, 06:46, $words)"))
        assertEquals("tess-nora", answer.thread.value)
        assertEquals(answer, read("message(tess-nora, 06:46, $words)"))
        assertNull(read("message(olin-nora, 06:46, $words)"))
        assertNull(read("thread(nora)"))
        assertContains(scope.advice("thread(nora)"), "tess-nora")
        assertEquals(Target.Thread(ThreadId("tess-nora")), read("thread(tess-nora)"))
    }

    @Test
    fun everyKindOfNoteAndQuestionIsInIt() {
        val kinds = episode.story.placed.mapTo(mutableSetOf<Class<*>>()) { it.note.javaClass }
        assertEquals(StoryNote::class.java.permittedSubclasses.toSet(), kinds)
        val pack = storyPacks(source, tree).single()
        assertEquals(Presentation.entries.toSet(), pack.interactions.mapTo(mutableSetOf()) { it.present })
        val media =
            pack.ops
                .filterIsInstance<Op.Say>()
                .map { it.body }
                .filterIsInstance<Body.Media>()
        assertEquals(setOf("photo", "video", "voice"), media.mapTo(mutableSetOf()) { it.kind })
    }

    @Test
    fun aGoodPartOfItsFlagsIsReadAndSomeNever() {
        val written = items.filterIsInstance<Item.Choice>().flatMap { it.options }.flatMap { it.flags }
        val read = items.filterIsInstance<Item.BranchOpen>().flatMapTo(mutableSetOf()) { it.expr.flags }
        assertEquals(emptySet(), read - written.toSet())
        assertTrue((written - read).isNotEmpty())
    }

    @Test
    @OptIn(ExperimentalPathApi::class)
    fun theScriptWritesTheSameBytesAgain() {
        val folder = Files.createTempDirectory("big")
        try {
            val python = if (File.separatorChar == '/') "python3" else "python"
            val script = root.resolve("tools/book3/make_big.py").toString()
            val run = ProcessBuilder(python, "-I", script, folder.toString()).inheritIO().start()
            assertTrue(run.waitFor() == GOOD)
            for (name in listOf("e1.story", "e1.bind.toml")) {
                val kept = root.resolve("titles/_fixtures/big/seasons/s1").resolve(name)
                assertContentEquals(kept.readBytes(), folder.resolve(name).readBytes(), name)
            }
        } finally {
            folder.deleteRecursively()
        }
    }

    private companion object {
        const val MESSAGES = 400
        const val BLOCKS = 222
        const val FIRST_PHONE = 1
        const val ENDINGS = 1
        const val GOOD = 0
        const val FIRST = 1
        const val CHANGES = 14
    }
}
