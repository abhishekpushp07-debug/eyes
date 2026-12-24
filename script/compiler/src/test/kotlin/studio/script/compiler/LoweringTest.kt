package studio.script.compiler

import studio.kernel.ThreadId
import studio.script.compiler.ast.Item
import studio.script.compiler.bind.Binder
import studio.script.compiler.lower.Lowering
import studio.script.compiler.read.ManifestReader
import studio.script.compiler.resolve.SeasonAssembler
import studio.script.model.ir.Anchor
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.testkit.Fixtures
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class LoweringTest {
    @Test
    fun comparesFirstSixtyLinesWithTheOpListing() {
        val root = Fixtures.repoRoot()
        val source = assertNotNull(ManifestReader.read(root.resolve("titles/tareekh")).getOrNull())
        val tree = SeasonAssembler.assemble(source, source.manifest.seasons.single())
        val episode = tree.episodes.first()
        val result = Lowering.lower(source, tree, episode)
        val value = assertNotNull(result.getOrNull(), result.problemsOrEmpty().toString())
        val prefix =
            value.pack.ops
                .zip(value.sources.refs)
                .takeWhile { (_, ref) -> ref.line <= FIRST_RANGE }
        val listing =
            prefix.map { (op, ref) ->
                "${ref.line}\t${op::class.simpleName}${if (op is Op.Ask) " ${op.interaction}" else ""}"
            }
        assertEquals(Files.readAllLines(root.resolve("script/compiler/src/test/fixtures/lower-first60.tsv")), listing)
    }

    @Test
    @Suppress("MagicNumber")
    fun faceToFaceAnswersStayInSceneAndTheNextProofTargetsTheMessageSender() {
        val source = storySource()
        val tree = Binder.bind(source, storyTree(source))
        val episode = tree.episodes.single { it.number == 5 }
        val lowered = assertNotNull(Lowering.lower(source, tree, episode).getOrNull())
        val ops = lowered.pack.ops

        fun ask(line: Int) = lowered.sources.refs.indexOfLast { it.line == line }
        val face = ask(137)
        assertEquals(Op.Enter(OpContext.InScene), ops.take(face).filterIsInstance<Op.Enter>().last())
        val question = lowered.pack.interactions[assertIs<Op.Ask>(ops[face]).interaction]
        assertTrue(question.options.all { it.say == null })
        val proof = ask(144)
        val thread = ThreadId("kunal-sethi")
        assertEquals(Op.Enter(OpContext.InThread(thread)), ops.take(proof).filterIsInstance<Op.Enter>().last())
        val followUp = lowered.pack.interactions[assertIs<Op.Ask>(ops[proof]).interaction]
        assertEquals(Anchor.LastFromContact(thread), followUp.anchor)
    }

    @Test
    fun neverEmitsBuilderNotesInMini() {
        val source =
            assertNotNull(ManifestReader.read(Fixtures.repoRoot().resolve("titles/_fixtures/mini")).getOrNull())
        val tree = SeasonAssembler.assemble(source, source.manifest.seasons.single())
        for (episode in tree.episodes) {
            val result = Lowering.lower(source, tree, episode)
            val pack =
                assertNotNull(
                    result.getOrNull(),
                    result.problemsOrEmpty().toString(),
                ).pack.encode().decodeToString()
            for (note in assertNotNull(
                episode.ast,
            ).items.filterIsInstance<Item.Note>()) {
                assertFalse(pack.contains(note.text))
            }
        }
    }

    private companion object {
        const val FIRST_RANGE = 60
    }
}
