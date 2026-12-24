package studio.testkit

import org.junit.Rule
import org.junit.rules.TemporaryFolder
import java.nio.file.Files
import java.nio.file.LinkOption.NOFOLLOW_LINKS
import java.nio.file.Path
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse

class GoldenTest {
    @get:Rule
    val temp = TemporaryFolder()

    private val module: Path get() = temp.root.toPath()
    private val directory: Path get() = module.resolve("src/test/golden")
    private val writer: GoldenFiles get() = GoldenFiles(module, update = true)
    private val reader: GoldenFiles get() = GoldenFiles(module, update = false)

    @Test
    fun explicitUpdateCreatesAndReplacesModuleGoldens() {
        writer.assertText("nested/sample", "before")
        writer.assertText("nested/sample", "one\r\ntwo\rthree\n")
        assertEquals("one\ntwo\nthree\n", Files.readString(directory.resolve("nested/sample")))
        reader.assertText("nested/sample", "one\ntwo\r\nthree\r")
        assertFalse(Files.exists(directory.resolve("nested/sample.actual")))
    }

    @Test
    fun oneChangedCharacterWritesActualAndReportsLineThree() {
        val expected = "first\nsecond\nthird\n"
        val actual = "first\nsecond\nThird\n"
        writer.assertText("sample", expected)
        val failure = assertFailsWith<AssertionError> { reader.assertText("sample", actual) }
        assertContains(failure.message.orEmpty(), "line 3")
        assertEquals(expected, Files.readString(directory.resolve("sample")))
        assertEquals(actual, Files.readString(directory.resolve("sample.actual")))
    }

    @Test
    fun missingGoldenNeverCreatesAnExpectation() {
        assertFailsWith<AssertionError> { reader.assertText("missing", "data") }
        assertFalse(Files.exists(directory.resolve("missing")))
        assertEquals("data", Files.readString(directory.resolve("missing.actual")))
    }

    @Test
    fun publicApiComparesByDefaultWhenTheGoldenIsMissing() {
        val expected = Path.of("src/test/golden/no-such-golden")
        val actual = expected.resolveSibling("no-such-golden.actual")
        assertFalse(Files.exists(expected, NOFOLLOW_LINKS))
        assertFalse(Files.exists(actual, NOFOLLOW_LINKS))
        val update = System.clearProperty("golden.update")
        try {
            val failure = assertFailsWith<AssertionError> { Golden.assertText("no-such-golden", "x") }
            assertContains(failure.message.orEmpty(), "Missing golden")
            assertFalse(Files.exists(expected, NOFOLLOW_LINKS))
            assertEquals("x", Files.readString(actual))
        } finally {
            if (update != null) System.setProperty("golden.update", update)
            Files.deleteIfExists(actual)
            Files.deleteIfExists(expected)
        }
    }

    @Test
    fun jsonObjectOrderAndWhitespaceAreInsignificantButArrayOrderMatters() {
        val original = """{"items":[1,2],"nested":{"a":true,"b":null}}"""
        writer.assertJson("sample.json", original)
        reader.assertJson("sample.json", """{ "nested": { "b": null, "a": true }, "items": [1, 2] }""")
        assertFailsWith<AssertionError> { reader.assertJson("sample.json", original.replace("[1,2]", "[2,1]")) }
        assertFailsWith<AssertionError> { writer.assertJson("sample.json", "[") }
        assertEquals(original, Files.readString(directory.resolve("sample.json")))
    }

    @Test
    fun publicApiRejectsAbsoluteAndEscapingNamesBeforeAnyWrite() {
        assertFailsWith<IllegalArgumentException> { Golden.assertText(module.resolve("file").toString(), "data") }
        assertFailsWith<IllegalArgumentException> { Golden.assertJson("../away", "null") }
        assertFailsWith<IllegalArgumentException> { writer.assertText("builders/file", "data") }
    }

    @Test
    fun refusesLinkedDirectoriesGoldensAndActuals() {
        writer.assertText("plain", "before")
        val outside = Files.createDirectory(module.resolve("outside"))
        val original = Files.writeString(outside.resolve("original"), "protected")
        Files.createSymbolicLink(directory.resolve("link"), outside)
        Files.createSymbolicLink(directory.resolve("linked"), original)
        Files.createSymbolicLink(directory.resolve("plain.actual"), original)
        assertFailsWith<IllegalArgumentException> { writer.assertText("link/original", "data") }
        assertFailsWith<IllegalArgumentException> { writer.assertText("linked", "data") }
        assertFailsWith<IllegalArgumentException> { reader.assertText("plain", "changed") }
        assertEquals("protected", Files.readString(original))
    }

    @Test
    fun replaceDoesNotTruncateTheSourceOfAHardLink() {
        writer.assertText("plain", "before")
        val original = Files.createLink(module.resolve("original"), directory.resolve("plain"))
        writer.assertText("plain", "after")
        assertEquals("before", Files.readString(original))
        assertEquals("after", Files.readString(directory.resolve("plain")))
    }
}
