package studio.script.cli

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import studio.script.cli.ArtRegions.Block
import studio.script.cli.ArtRegions.Image
import studio.script.cli.ArtRegions.Region
import studio.script.cli.ArtRegions.Target
import java.io.ByteArrayOutputStream
import java.io.PrintStream

class ArtRegionsTest {
    @get:Rule val folder = TemporaryFolder()

    private val regions = List(4) { index ->
        Region("box$index", "rect", listOf(index / 4.0, 0.0, 0.25, 1.0), "Band $index")
    }
    private val header = "[[art]]\nasset = \"pair\""
    private val art = header + regions.joinToString("") {
        "\n\n[[art.regions]]\nid = \"${it.id}\"\nshape = \"rect\"\n" +
            "coords = ${it.coords}\naltLabel = \"${it.label}\""
    }
    private val image = Image("pair", "synthetic/pair.webp", art, 1600, 900)
    private val targets = listOf(
        Target("pair", "first", "A", "box1"),
        Target("pair", "first", "B", "box2"),
        Target("other", "ignored", "B", "box2"),
        Target("pair", "next", "C", "box2"),
    )
    private val output = ByteArrayOutputStream()
    private val printed get() = output.toString().trimEnd()

    // Test double for this fixture's editor export only.
    private fun parse(text: String): Block {
        val tables = text.split("\n\n[[art.regions]]\n")
        require(tables.first() == header)
        return Block("pair", tables.drop(1).map { row ->
            val fields = row.lines().associate { it.substringBefore(" = ") to it.substringAfter(" = ").trim('"') }
            require(fields.keys == setOf("id", "shape", "coords", "altLabel"))
            val coords = fields.getValue("coords").removeSurrounding("[", "]").split(",").map(String::toDouble)
            Region(fields.getValue("id"), fields.getValue("shape"), coords, fields.getValue("altLabel"))
        })
    }

    private fun run(
        vararg args: String,
        images: List<Image> = listOf(image),
        links: List<Target> = targets,
        parser: (String) -> Block = ::parse,
        validate: (Image, Block) -> List<String> = { _, _ -> emptyList() },
    ): Int {
        output.reset()
        return ArtRegions.run(arrayOf("art", "regions", *args), images, links, PrintStream(output), parser, validate)
    }

    @Test fun printFourRegionsThenCheckRenameAgainstEveryQuestionWithoutWriting() {
        assertEquals(0, run("pair", parser = { error("Unexpected parse") }))
        assertEquals("${image.path}\n$art", printed)
        val file = folder.newFile()
        file.writeText(printed.substringAfter('\n'))
        assertEquals(0, run("--check", file.path) { source, block ->
            assertEquals(image, source)
            assertEquals(regions, block.regions)
            emptyList()
        })
        val renamed = art.replace("box2", "new")
        file.writeText(renamed)
        assertEquals(1, run("--check", file.path))
        assertEquals("Question first option B loses region box2\nQuestion next option C loses region box2", printed)
        assertEquals(renamed, file.readText())
        assertEquals(0, run("pair"))
        assertEquals("${image.path}\n$art", printed)
    }

    @Test fun geometryAndOrphansAreReportedTogether() {
        val file = folder.newFile()
        file.writeText(art.replace("box2", "box1").replace("Band 1", ""))
        assertEquals(1, run("--check", file.path) { source, block ->
            assertEquals(1600 to 900, source.width to source.height)
            assertEquals(false, block.scan)
            listOf("overlap")
        })
        assertEquals(listOf("Missing label or scan words", "Duplicate region box1", "overlap",
            "Question first option B loses region box2", "Question next option C loses region box2"),
            printed.lines())
    }

    @Test fun scanUsesItsOwnValidationAndAnonymousLines() {
        val file = folder.newFile()
        val scan = Block("pair", listOf(regions.first().copy(id = "")), scan = true)
        assertEquals(1, run("--check", file.path, parser = { scan }))
        assertTrue("Wrong binding kind" in printed)
        var checked = false
        assertEquals(0, run("--check", file.path, images = listOf(image.copy(scan = true)),
            links = emptyList(), parser = { scan }) { src, b ->
            checked = src.scan && b.scan
            emptyList()
        })
        assertTrue(checked)
    }

    @Test fun invalidImageAndAmbiguityNeverGuess() {
        assertEquals(1, run("absent"))
        assertEquals(1, run("pair", images = listOf(image, image)))
        assertEquals(1, run("pair", images = listOf(image.copy(width = 0))))
        assertEquals(1, run("--check", folder.newFile().path, parser = { Block("other", regions) }))
    }

    @Test fun malformedMissingAndWrongArgumentsFailCleanly() {
        assertEquals(2, run())
        assertEquals(2, run("--check"))
        assertEquals(2, run("pair", "other"))
        assertEquals(2, run("--write"))
        assertEquals(1, run("--check", folder.root.resolve("missing").path))
        assertEquals("Cannot read region export", printed)
        assertEquals(1, run("--check", folder.newFile().path))
        assertEquals("Invalid region export", printed)
    }

    @Test fun missingRegionFieldFailsCleanly() {
        val file = folder.newFile()
        file.writeText(art.replace("shape = \"rect\"\n", ""))
        assertEquals(1, run("--check", file.path))
        assertEquals("Invalid region export", printed)
    }
}
