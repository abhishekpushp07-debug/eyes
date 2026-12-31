package studio.script.compiler

import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import studio.kernel.Outcome
import studio.kernel.ProblemCode
import studio.script.compiler.bind.*
import studio.script.compiler.read.TitleSource
import studio.script.compiler.read.TomlSource

class LinkedScanTest {
    @get:Rule val folder = TemporaryFolder()

    private fun scan(
        file: String = "box",
        late: Boolean = false,
        regions: Boolean = true,
        third: String = "1.0",
        release: Boolean = true,
        last: String = "azure",
    ): Outcome<ScannedPapers> {
        val script = """
            = EP 1 | Test | 1 Jan 2028 | Test
            @ Test
            12:00 A: amber [voice note, 0.15]
            12:00 A: "azure"
            * ready
            + P01 | "label" | “one two”
            * later
        """.trimIndent()
        val tree = linkedSeason(script)
        check(tree.problems.isEmpty()) { tree.problems }
        val manifest = folder.newFile()
        val event = if (late) "later" else "ready"
        manifest.writeText("""
            [[folder]]
            id = "a"
            name = "A"
            [[file]]
            id = "$file"
            folder = "a"
            name = "Sheet"
            date = "1 Jan 2028"
            kind = "document"
            doc = "d"
            visibleFrom = { episode = 1, anchor = 'event("$event")' }
        """.trimIndent())
        val directory = TitleSource(TomlSource.read(manifest.toPath())).fileDeclarations().getOrNull()!!
        val anchors = Anchors(tree, tree.episodes.single(), directory)
        val binding = folder.newFile()
        binding.writeText("""
            [[pin]]
            id = "P01"
            source = "file($file)"
            grant = "manual"
            [[doc]]
            id = "d"
            kind = "scan"
            fallback = "base"
            image = "img"
            pin = "P01"
        """.trimIndent() + "\n")
        listOf("one", "two", "amber", last).forEachIndexed { i, word ->
            binding.appendText("[[doc.line]]\nwords = '$word'\n")
            val right = if (i == 2) third else "1.0"
            if (regions) binding.appendText("region = [0, ${i * 0.25}, $right, ${(i + 1) * 0.25}]\n")
        }
        val parsed = BindingFile.read(binding.toPath())
        if (parsed is Outcome.Err) return parsed
        return parsed.getOrNull()!!.scannedPapers(
            anchors, mapOf("base" to DocBindingV2.Template()), emptyMap(),
            mapOf("img" to ScanBinding.Photo(512, 512, 4000, true)), emptyMap(), release,
        )
    }

    @Test fun fileAliasAndPairedTranscript() {
        val result = scan().getOrNull()!!
        val page = result.scans.getValue("d")
        assertEquals(4, page.regions.size)
        assertEquals("box", result.table.rows.single().file)
        assertEquals(result.table.rows.single(), page.report)
        assertFalse(result.table.failed)
    }

    @Test fun lateGrantEvenWithIdenticalIds() {
        val issue = scan("d", late = true).problemsOrEmpty().single()
        assertEquals(ProblemCode.BIND_PIN_SOURCE_UNREACHABLE, issue.code)
    }

    @Test fun positionedBoundsAndType() {
        for (edge in listOf("1.1", "'1.0'")) {
            val issue = scan(third = edge).problemsOrEmpty().single()
            assertEquals("BIND_REGION_BOUNDS", issue.message)
            assertEquals(17, issue.ref?.line)
        }
    }

    @Test fun missingRegionsPreserveWordsOnlyInDevelopment() {
        val page = scan(regions = false, release = false).getOrNull()!!.scans.getValue("d")
        assertEquals(listOf("regions owed"), page.warnings)
        assertEquals(listOf("one", "two", "amber", "azure"), page.fallback.indexedLines().map { it.text })
        assertEquals("BIND_SCAN_INCOMPLETE", scan(regions = false).problemsOrEmpty().single().message)
    }

    @Test fun mediaSyntaxCannotSupplyExtraWords() {
        assertEquals("BIND_SCAN_TRANSCRIPTION", scan(last = "voice").problemsOrEmpty().single().message)
    }
}
