package studio.script.cli

import org.junit.Rule
import org.junit.rules.TemporaryFolder
import studio.engine.vm.Block
import studio.engine.vm.Emit
import studio.engine.vm.Input
import studio.engine.vm.Vm
import studio.engine.world.Item
import studio.engine.world.World
import studio.script.compiler.emit.Emitter
import studio.script.compiler.read.ManifestReader
import studio.script.model.ir.Body
import studio.script.model.pack.PackCodec
import studio.script.model.pack.TitlePack
import java.nio.file.Files
import java.nio.file.Path
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

internal class LooseBoundaryTest {
    @get:Rule
    val temporary = TemporaryFolder()

    @Test
    fun placesAndNonChatSpeakersNeedAThreadBeforeTheNextMessage() {
        val rules = "# Rules\n\nPlaces: Office, Courtyard"
        for (event in listOf("Office · They meet", "09:01 · Courtyard · They meet", "Visitor: \"Come in.\"")) {
            assertEquals(listOf(LooseProblem("LOOSE_THREAD_NEEDED", MESSAGE_LINE)), checkEvent(event, rules).problems)
        }
        for (event in listOf("Outside · They meet", "Later: \"Come in.\"")) {
            assertTrue(checkEvent(event, rules).problems.isEmpty())
        }
        assertTrue(checkEvent("Office · They meet", rules, reopen = true).problems.isEmpty())
    }

    @Test
    fun oldRulesRemainOptionalAndThenIsAWriterNote() {
        for (rules in listOf(null, "# Rules\n\nKeep notes short.")) {
            val chapter = checkEvent("Office · They meet", rules)
            assertTrue(chapter.problems.isEmpty())
            assertEquals(FIRST, chapter.counts.notes)
        }
    }

    @Test
    fun aChatDeclaredInAnEarlierChapterStillCountsAsAChat() {
        val folder = temporary.newFolder().toPath()
        val first = Files.createDirectories(folder.resolve("e01"))
        Files.writeString(
            first.resolve("e01.txt"),
            "= EP 1 | Demo | 1 Jan 2030 | Demo\n@ Earlier\n09:00 Earlier: Hello.\n! Done",
        )
        val second = Files.createDirectories(folder.resolve("e02"))
        Files.writeString(
            second.resolve("e02.txt"),
            """
            = EP 2 | Demo | 2 Jan 2030 | Demo
            @ B
            09:00 B: Hi.
            * Earlier: "Come in."
            09:01 ME: Good.
            ! Done
            """.trimIndent(),
        )
        for (chapter in checkLoose(folder)) assertTrue(chapter.problems.isEmpty())
    }

    @Test
    fun aTypedChatIsRecognizedByItsTitle() {
        val chapter = checkEvent("Later: \"Come in.\"", rules = null, heading = "SMS · Later")
        assertTrue(chapter.problems.isEmpty())
    }

    @Test
    fun rulesNeverFollowSymbolicLinks() {
        val folder = temporary.newFolder().toPath()
        val outside = temporary.newFile().toPath()
        Files.createSymbolicLink(folder.resolve("RULES.md"), outside)
        assertFailsWith<IllegalArgumentException> { checkLoose(folder) }
    }

    @Test
    fun quotedAnswerWithoutAnOutcomeSendsThePlayersLineAndContinues() {
        val folder = temporary.newFolder().toPath()
        val script =
            """
            = EP 1 | Demo | 1 Jan 2030 | Demo
            @ B
            09:00 B: Can you check?
            ? Reply
            - [ok] ME: "$ANSWER"
            09:01 B: Thanks.
            ! Done
            """.trimIndent()
        val chapters = Files.createDirectories(folder.resolve("chapters/e01"))
        Files.writeString(chapters.resolve("e01.txt"), script)
        assertTrue(checkLoose(chapters.parent).single().problems.isEmpty())

        val titleDir = writeDemoTitle(folder, script)
        val source = assertNotNull(ManifestReader.read(titleDir).getOrNull())
        val emitted = Emitter.emit(source, folder.resolve("compiled"))
        val packDir = assertNotNull(emitted.getOrNull(), emitted.problemsOrEmpty().map { it.code }.toString())
        val title = assertNotNull(TitlePack.decode(Files.readAllBytes(packDir.resolve("title.pack"))).getOrNull())
        val episode = assertNotNull(PackCodec.V1.decode(Files.readAllBytes(packDir.resolve("s1/e01.pack"))).getOrNull())
        val waiting = Vm.run(episode, World.start(title, episode))
        val choice = assertIs<Block.NeedsChoice>(waiting.block)
        val reply = Input.Choose(choice.interaction, FIRST_OPTION)
        val accepted = assertNotNull(Vm.apply(episode, waiting.world, reply).getOrNull())
        val bubbles = accepted.emits.filterIsInstance<Emit.ItemAdded>().mapNotNull { it.item as? Item.Bubble }
        assertEquals(waiting.world.player, bubbles.first().from)
        assertEquals(listOf(Body.Text(ANSWER), Body.Text("Thanks.")), bubbles.map { it.body })
        assertEquals(Block.Ended, accepted.block)
    }

    private fun writeDemoTitle(
        folder: Path,
        script: String,
    ): Path {
        val titleDir = Files.createDirectories(folder.resolve("title"))
        Files.writeString(
            titleDir.resolve("title.toml"),
            """
            id = 'demo'
            name = 'Demo'
            version = 1
            engineApi = 1
            seasons = [{ id = 's1', name = 'Demo', episodes = [{ id = 'e1', number = 1, file = 'e1.txt' }] }]
            """.trimIndent(),
        )
        Files.writeString(
            titleDir.resolve("cast.toml"),
            "contacts = [{ id = 'self', name = 'ME', kind = 'ME' }, { id = 'guest', name = 'B', kind = 'PERSON' }]",
        )
        val season = Files.createDirectories(titleDir.resolve("seasons/s1"))
        Files.writeString(season.resolve("e1.txt"), script)
        return titleDir
    }

    private fun checkEvent(
        event: String,
        rules: String?,
        reopen: Boolean = false,
        heading: String = "Later",
    ): LooseChapter {
        val folder = temporary.newFolder().toPath()
        val chapter = Files.createDirectories(folder.resolve("e01"))
        rules?.let { Files.writeString(folder.resolve("RULES.md"), it) }
        val returnToChat = if (reopen) "@ B" else "# THEN: Continue"
        Files.writeString(
            chapter.resolve("e01.txt"),
            """
            = EP 1 | Demo | 1 Jan 2030 | Demo
            @ B
            09:00 B: Hi.
            * $event
            $returnToChat
            09:02 ME: Good.
            @ $heading
            09:03 Later: Hello.
            ! Done
            """.trimIndent(),
        )
        return checkLoose(folder).single()
    }

    private companion object {
        const val FIRST = 1
        const val FIRST_OPTION = 0
        const val MESSAGE_LINE = 6
        const val ANSWER = "I can check."
    }
}
