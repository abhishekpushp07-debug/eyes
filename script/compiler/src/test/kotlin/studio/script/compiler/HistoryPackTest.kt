package studio.script.compiler

import kotlinx.serialization.json.Json
import org.junit.Rule
import org.junit.rules.TemporaryFolder
import studio.kernel.ProblemCode
import studio.kernel.ThreadId
import studio.script.compiler.bind.BindingFile
import studio.script.compiler.bind.infoTarget
import studio.script.compiler.emit.Emitter
import studio.script.compiler.read.ManifestReader
import studio.script.compiler.read.TitleWalker
import studio.script.model.ir.Anchor
import studio.script.model.ir.InfoTarget
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.Target
import studio.script.model.pack.PackCodec
import studio.script.model.pack.TitlePack
import studio.testkit.Fixtures
import java.nio.file.Files
import java.nio.file.Path
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

// Synthetic mini-title dates and sequence positions are deliberately fixed.
@Suppress("MagicNumber")
internal class HistoryPackTest {
    @get:Rule
    val folder = TemporaryFolder()

    private fun mini(): Path {
        val root = folder.newFolder().toPath()
        val mini = Fixtures.repoRoot().resolve("titles/_fixtures/mini")
        for (file in TitleWalker.files(mini)) {
            val dest = root.resolve(mini.relativize(file))
            Files.createDirectories(dest.parent)
            Files.copy(file, dest)
        }
        return root
    }

    @Test
    fun historicalMessagesAppearOnceInTheTitleAndNeverInALiveDelivery() {
        val root = mini()
        Files.writeString(
            root.resolve("seeds.toml"),
            """
            [[seed]]
            thread = "old-desk"
            messages = [
              {date="3 Jan 1901",time="08:15",sender="ash",text="Third"},
              {date="1 Jan 1901",time="07:00",sender="nell",text="First"},
              {date="2 Jan 1901",time="07:00",sender="ash",text="Second"},
            ]
            """.trimIndent(),
        )
        val source = assertNotNull(ManifestReader.read(root).getOrNull())
        val dir = assertNotNull(Emitter.emit(source, folder.newFolder().toPath()).getOrNull())
        val raw = Files.readAllBytes(dir.resolve("title.pack"))
        val title = assertNotNull(TitlePack.decode(raw).getOrNull())
        val history = assertNotNull(title.seeds)
        val archive = ThreadId("old-desk")
        val entries = history.entries.filter { it.thread == archive }
        assertTrue(entries.size > 3)
        assertEquals(listOf("First", "Second", "Third"), entries.take(3).map { it.text })
        assertEquals((-history.entries.size.toLong()..-1L).toList(), history.entries.map { it.seq })
        assertTrue(raw.contentEquals(title.encode()))
        val episode = assertNotNull(PackCodec.V1.decode(Files.readAllBytes(dir.resolve("s1/e01.pack"))).getOrNull())
        var active = false
        for (op in episode.ops) {
            if (op is Op.Enter) active = (op.context as? OpContext.InThread)?.id == archive
            assertFalse(active && op is Op.Say)
        }
    }

    @Test
    fun aProofCanPointToASeedBeforeAnyLiveReply() {
        val root = mini()
        val episode = root.resolve("seasons/s1/e1.story")
        val lines = Files.readAllLines(episode).toMutableList()
        val prompt = lines.indexOfFirst { it.startsWith("? Show") }
        assertTrue(prompt > 0)
        lines[prompt] = "? Show \"archived stamp\"."
        val previous = lines.take(prompt).last { it.startsWith("@ ") }
        val end = lines.drop(prompt).indexOfFirst { it.startsWith("% IF") }
        assertTrue(end > 0)
        lines.add(prompt + end, previous)
        lines.add(prompt, "@ ARCHIVE · Returns")
        Files.write(episode, lines)
        val source = assertNotNull(ManifestReader.read(root).getOrNull())
        val missing = Emitter.emit(source, folder.newFolder().toPath())
        assertTrue(missing.problemsOrEmpty().any { it.code == ProblemCode.SEMANTIC_PROOF_ANCHOR_MISSING })
        Files.writeString(
            root.resolve("seeds.toml"),
            """
            [[seed]]
            thread = "old-desk"
            messages = [{date="1 Jan 1901",time="07:00",sender="nell",text="An archived stamp"}]
            """.trimIndent(),
        )
        val updated = assertNotNull(ManifestReader.read(root).getOrNull())
        val result = Emitter.emit(updated, folder.newFolder().toPath())
        val dir = assertNotNull(result.getOrNull(), result.problemsOrEmpty().map { it.code }.toString())
        val decoded = PackCodec.V1.decode(Files.readAllBytes(dir.resolve("s1/e01.pack")))
        val proofs = assertNotNull(decoded.getOrNull()).interactions.mapNotNull { it.anchor }
        assertTrue(Anchor.ByText(ThreadId("old-desk"), "archived stamp") in proofs)
    }

    @Test
    fun invalidSeedCannotReplaceThePreviousPack() {
        val root = mini()
        val out = folder.newFolder().toPath()
        val source = assertNotNull(ManifestReader.read(root).getOrNull())
        val dir = assertNotNull(Emitter.emit(source, out).getOrNull())
        val previous = Files.readAllBytes(dir.resolve("title.pack"))
        Files.writeString(root.resolve("seeds.toml"), "[[seed]]\nthread='missing'\ncount=1")
        val updated = assertNotNull(ManifestReader.read(root).getOrNull())
        val error = Emitter.emit(updated, out)
        assertNull(error.getOrNull())
        assertTrue(error.problemsOrEmpty().any { it.code == ProblemCode.BIND_SEED_THREAD_UNKNOWN })
        assertTrue(previous.contentEquals(Files.readAllBytes(dir.resolve("title.pack"))))
    }

    @Test
    fun infoPagesAndTargetsKeepTheirEpisodeAndRevealScope() {
        val root = mini()
        val binding = root.resolve("seasons/s1/e1.bind.toml")
        Files.writeString(
            binding,
            """
            [[info]]
            thread = "desk"
            createdBy = "ash"
            createdOn = "1 Feb 2025"
            visibleFrom = 4
            pinnedEntries = [{row="one", text="First"}, {row="two", text="Second"}]
            pastMembers = [
              {row="a", member="nell", added="1 Feb 2025", removed="2 Feb 2025 · 14:20"},
              {row="b", member="kit", added="2 Feb 2025", removed="3 Feb 2025 · 09:10"},
            ]
            """.trimIndent(),
        )
        val source = assertNotNull(ManifestReader.read(root).getOrNull())
        val dir = assertNotNull(Emitter.emit(source, folder.newFolder().toPath()).getOrNull())

        fun episode(file: String) =
            assertNotNull(PackCodec.V1.decode(Files.readAllBytes(dir.resolve(file))).getOrNull())
        val page = episode("s1/e01.pack").infoPages.single()
        assertEquals(2, page.pinnedEntries.size)
        assertEquals(2, page.pastMembers.size)
        assertTrue(page.pastMembers.all { it.removed > assertNotNull(it.added) })
        assertTrue(episode("s1/e02.pack").infoPages.isEmpty())
        val file = assertNotNull(BindingFile.read(binding).getOrNull())
        val target = InfoTarget(ThreadId("desk"), "b")
        assertEquals(target, infoTarget(file, "desk, b"))
        assertNull(infoTarget(file, "desk, missing"))
        assertNull(infoTarget(file, "desk, description"))
        assertNull(infoTarget(file, "other, b"))
        assertNull(page.target("b", 3))
        assertEquals(target, page.target("b", 4))
        val encoded = Json.encodeToString(Target.serializer(), target)
        assertEquals(target, Json.decodeFromString(Target.serializer(), encoded))
    }
}
