package studio.script.compiler

import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import studio.kernel.Outcome
import studio.kernel.ProblemCode
import studio.script.compiler.bind.*
import studio.script.compiler.check.Transcription
import studio.script.compiler.check.transcribeGranted
import studio.script.compiler.read.TitleSource
import studio.script.compiler.read.TomlSource
import studio.script.compiler.resolve.*

class LinkedPaperTest {
    @get:Rule val folder = TemporaryFolder()

    private fun paper(
        words: String,
        release: Boolean = true,
        event: String = "* ready",
        after: String = "",
        source: String = "file(box)",
        grant: String = "manual",
        description: String = "注‘amber’と「teal」",
    ): Outcome<Transcription.Table> {
        val script = """
            = EP 2 | Test | 1 Jan 2028 | Test
            @ Test
            12:00 A: amber [voice note, 0.15]
            12:00 A: "azure"
            12:01 A: [forwarded: linen]
            12:02 A: [forwarded] [video loop hidden] clear
            12:03 A: [photo] [video loop quartz] bright
            % IF NORTH | route
            $event
            + P02 | "ignore" | $description
            $after
            % END
        """.trimIndent()
        val first = """
            = EP 1 | Start | 1 Jan 2028 | Test
            @ Test
            12:00 A: foreign
            ? Route
            - [ok] A => {NORTH}
            - [x] B => {SOUTH}
        """.trimIndent()
        val tree = linkedSeason(first, script)
        check(tree.problems.isEmpty()) { tree.problems }
        val ep = tree.episodes.last()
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
            id = "P02"
            source = "$source"
            grant = "$grant"
        """.trimIndent())
        val input = BindingFile.read(binding.toPath()).getOrNull()!!
        return input.transcribeGranted(
            mapOf("base" to DocBindingV2.Template()), emptyMap(), release, Anchors(tree, ep, directory),
        )
    }

    @Test fun pairedWordsRemainAvailable() {
        val table = paper("amber teal azure").getOrNull()!!
        assertEquals(emptyList<String>(), table.rows.single().additions)
        assertFalse(table.failed)
    }

    @Test fun syntaxAndOtherEpisodesAreNotProse() {
        val table = paper("amber teal voice note foreign").getOrNull()!!
        assertEquals(setOf("voice", "note", "foreign"), table.rows.single().additions.toSet())
    }

    @Test fun pairingDoesNotShiftTheGrantAcrossBranches() {
        val sibling = "* ready\n            % END\n            % IF SOUTH | other"
        val late = paper("amber teal", event = "", after = "* ready")
        for (denied in listOf(paper("amber teal", event = sibling), late)) {
            val error = denied.problemsOrEmpty().single()
            assertEquals(ProblemCode.BIND_PIN_SOURCE_UNREACHABLE, error.code)
            assertEquals(8, error.ref?.line)
        }
    }

    @Test fun onlyRenderedPayloadsSupplyWords() {
        val table = paper("amber teal linen clear bright quartz hidden forwarded loop").getOrNull()!!
        assertEquals(listOf("hidden", "forwarded", "loop"), table.rows.single().additions)
    }

    @Test fun automaticGrantStillComparesTheDeclaredAlias() {
        val table = paper("teal amber", grant = "auto").getOrNull()!!
        assertTrue(table.failed)
        with(table.rows.single()) {
            assertEquals("box", file)
            assertEquals(listOf("teal"), missing)
            assertEquals(listOf("teal amber"), actualLines)
        }
        assertTrue(paper("teal amber", source = "scene", grant = "auto").getOrNull()!!.rows.isEmpty())
    }

    @Test fun malformedFileSelectorCannotSkipTheComparison() {
        for (source in listOf("file (box)", " FILE(box)", "file  (box)", "file (absent)")) {
            val result = paper("teal amber", source = source, grant = "auto")
            assertNull(source, result.getOrNull())
            val problem = result.problemsOrEmpty().single()
            assertEquals(ProblemCode.BIND_INVALID, problem.code)
            assertEquals(8, problem.ref?.line)
        }
    }
}
