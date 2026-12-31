package studio.script.compiler

import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import studio.kernel.Outcome
import studio.kernel.ProblemCode
import studio.script.compiler.ast.AstBuilder
import studio.script.compiler.ast.Item
import studio.script.compiler.bind.*
import studio.script.compiler.check.Transcription
import studio.script.compiler.check.transcribeGranted
import studio.script.compiler.lex.Lexer
import studio.script.compiler.parse.EpisodeParser
import studio.script.compiler.read.TitleSource
import studio.script.compiler.read.TomlSource
import studio.script.compiler.resolve.*

class PositionedPaperTest {
    @get:Rule val folder = TemporaryFolder()

    private fun paper(
        words: String,
        release: Boolean = true,
        event: String = "* ready",
        after: String = "",
        description: String = "注‘amber’と「teal」",
    ): Outcome<Transcription.Table> {
        val script = """
            = EP 2 | Test | 1 Jan 2028 | Test
            @ Test
            12:00 A: amber
            % IF A | route
            $event
            + p | "ignore" | $description
            $after
            % END
        """.trimIndent()
        val raw = EpisodeParser.parse(Lexer.lines(script), "input").getOrNull()!!
        val ast = AstBuilder.build(raw).getOrNull()!!
        assertEquals(6 + event.count { it == '\n' }, ast.items.filterIsInstance<Item.Pin>().single().ref.line)
        val branches = BranchBlocks.build(ast, FlagRegistry())
        assertTrue(branches.problems.isEmpty())
        val ep = SeasonEpisode(ast.number, Ast(ast.items), branches.blocks)
        val manifest = folder.newFile()
        manifest.writeText("""
            [[folder]]
            id = "a"
            name = "A"
            [[file]]
            id = "box"
            folder = "a"
            name = "Sheet"
            date = "1 Jan 2028"
            kind = "document"
            doc = "d"
            visibleFrom = { episode = 2, anchor = 'event("ready")' }
        """.trimIndent())
        val directory = TitleSource(TomlSource.read(manifest.toPath())).fileDeclarations().getOrNull()!!
        val binding = folder.newFile()
        binding.writeText("""
            [[doc]]
            id = "d"
            template = "base"
            [[doc.block]]
            kind = "para"
            words = ["$words"]

            [[pin]]
            id = "p"
            source = "file(box)"
            grant = "manual"
        """.trimIndent())
        val input = BindingFile.read(binding.toPath()).getOrNull()!!
        return input.transcribeGranted(
            mapOf("base" to DocBindingV2.Template()), emptyMap(), release, Anchors(SeasonTree(listOf(ep)), ep, directory),
        )
    }

    @Test fun sharedVocabularyDoesNotExcuseReversedPassages() {
        for (release in listOf(false, true)) {
            val table = paper("teal amber", release).getOrNull()!!
            assertEquals(release, table.failed)
            with(table.rows.single()) {
                assertEquals(listOf("amber"), found)
                assertEquals(listOf("teal"), missing)
                assertEquals(listOf("teal amber"), actualLines)
                assertTrue(additions.isEmpty())
            }
        }
    }

    @Test fun adjacentScriptAndInternalApostropheKeepTheirBoundaries() {
        val table = paper("can't stop teal", description = "注‘can’t stop’と「teal」").getOrNull()!!
        assertFalse(table.failed)
        assertEquals(listOf("can’t stop", "teal"), table.rows.single().found)
    }

    @Test fun straightQuotesInContinuousProsePreserveInternalApostrophes() {
        val text = "記'can't stop'後「teal」"
        val clean = paper("can't stop teal", description = text).getOrNull()!!
        assertEquals(listOf("can't stop", "teal"), clean.rows.single().found)
        assertFalse(clean.failed)
        val reversed = paper("teal can't stop", description = text).getOrNull()!!
        assertEquals(listOf("teal"), reversed.rows.single().missing)
        assertTrue(reversed.failed)
    }

    @Test fun combiningMarksOnThePrefixKeepTheSamePassageBoundary() {
        for (prefix in listOf("が", "か\u3099")) {
            val reversed = paper("teal amber", description = "${prefix}'amber'カ「teal」").getOrNull()!!
            assertEquals(listOf("amber"), reversed.rows.single().found)
            assertEquals(listOf("teal"), reversed.rows.single().missing)
            assertTrue(reversed.failed)
        }
    }

    @Test fun lateEventReportsTheRealBindingLine() {
        val error = paper("amber teal", event = "", after = "* ready").problemsOrEmpty().single()
        assertEquals(ProblemCode.BIND_PIN_SOURCE_UNREACHABLE, error.code)
        assertEquals(8, error.ref?.line)
    }

    @Test fun eventInsideADifferentBranchCannotGrantTheFile() {
        val denied = paper("amber teal", event = "* ready\n            % END\n            % IF B | other")
        assertEquals(ProblemCode.BIND_PIN_SOURCE_UNREACHABLE, denied.problemsOrEmpty().single().code)
    }

    @Test fun addedWordsAreIndependentOfThePinTitle() {
        val table = paper("amber teal ignore").getOrNull()!!
        assertTrue(table.failed)
        assertEquals(listOf("ignore"), table.rows.single().additions)
    }
}
