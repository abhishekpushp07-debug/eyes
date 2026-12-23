package studio.kernel

import studio.testkit.Fixtures
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class SlugTest {
    @Test
    fun displayNames() {
        checkSlug("Datta (lights)", "datta-lights")
        checkSlug("GROUP · Court Room 6", "group-court-room-6")
        checkSlug("+91 ••••• ••001", "91-001")
        checkSlug("Mrs D'Mello", "mrs-dmello")
        checkSlug("Ána D’Angelo", "ana-dangelo")
        checkSlug("O''Brien", "obrien")
    }

    @Test
    fun honorificAndTwoNamesFromTheMeasuredCast() {
        // This includes the inspector. Read from the fixture so title-specific vocabulary stays out of source.
        val golden = Fixtures.repoRoot().resolve("titles/_fixtures/golden")
        val rows =
            Files.newDirectoryStream(golden).use { dirs ->
                dirs
                    .map {
                        it.resolve(
                            "cast-measured.tsv",
                        )
                    }.filter { Files.isRegularFile(it) }
                    .flatMap { Files.readAllLines(it) }
            }
        val pattern = Regex("""([a-zA-Z]+)\. ([a-zA-Z]+) ([a-zA-Z]+)""")
        val matches = rows.mapNotNull { pattern.matchEntire(it.substringAfter('\t').substringBefore('\t')) }
        assertTrue(matches.isNotEmpty())
        for (match in matches) {
            val (title, first, last) = match.destructured
            checkSlug(match.value, "$title-$first-$last".lowercase())
        }
    }

    @Test
    fun emptyFallbackUsesLowEightHexDigitsOfOriginalName() {
        checkSlug("", "x84222325")
        checkSlug("🙏", "x7504d9cc")
        checkSlug("...", "xec4b1219")
    }

    @Test
    fun truncationCannotLeaveTrailingSeparator() {
        val full = "a".repeat(MAX_SLUG_LENGTH)
        val short = full.dropLast(ONE)
        checkSlug("$full more", full)
        checkSlug("$short more", short)
    }

    private fun checkSlug(
        input: String,
        expected: String,
    ) {
        val slug = Slug.of(input)
        assertEquals(expected, slug)
        assertEquals(slug, Slug.of(slug))
    }

    private companion object {
        const val ONE = 1
    }
}
