package studio.kernel

import studio.testkit.Fixtures
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class FoldTest {
    @Test
    fun namesAccentsAndPunctuation() {
        val displayName = Fixtures.read("kernel/src/test/fixtures/fold-name").trimEnd()
        assertEquals("dmello", Fold.normalize(displayName))
        assertEquals("dmello", Fold.normalize(" D’MÉLLO "))
        assertEquals("emile cafe", Fold.normalize("Émile—“CAFE\u0301”"))
        assertEquals("i a", Fold.normalize("İ 𝐀"))
        assertEquals(listOf("paanch", "kursiyan"), Fold.tokens("Paanch kursiyan."))
        assertEquals(emptyList(), Fold.tokens(" \n .?!\t"))
    }

    @Test
    fun onlySeparatorsBetweenDigitsMakeTimes() {
        assertEquals(listOf("21:15"), Fold.tokens("21.15"))
        assertEquals(Fold.tokens("21.15"), Fold.tokens("21:15"))
        assertEquals("a b c 7 8 d", Fold.normalize("a.b:c.7 .8:d"))
        assertEquals("१२:३४", Fold.normalize("१२.३४"))
    }

    @Test
    fun emojiStayWholeEvenWithoutSpaces() {
        val words = listOf("hi", "🙏🏽", "👩‍💻", "🇮🇳", "🫡", "❤️", "1️⃣", "ok")
        val input = words.joinToString("")
        assertEquals(words, Fold.tokens(input))
        assertEquals(words.joinToString(" "), Fold.normalize(Fold.normalize(input)))
    }

    @Test
    fun idempotentOnThreeHundredScriptLines() {
        // The mini fixture is absent in this checkout. Sample six real episodes without copying title text.
        val titles = Fixtures.repoRoot().resolve("titles")
        val season =
            Files.newDirectoryStream(titles).use { dirs ->
                dirs
                    .map { it.resolve("seasons/s1") }
                    .filter { Files.isRegularFile(it.resolve("e6.txt")) }
                    .sorted()
                    .first()
            }
        val lines =
            (FIRST_EPISODE..LAST_EPISODE).flatMap { episode ->
                val rows = Files.readAllLines(season.resolve("e$episode.txt")).filter(String::isNotBlank)
                assertTrue(rows.size >= PER_EPISODE)
                List(PER_EPISODE) { rows[it * rows.size / PER_EPISODE] }
            }
        assertEquals(SAMPLE, lines.size)
        lines.forEachIndexed { index, raw ->
            val folded = Fold.normalize(raw)
            assertTrue(Fold.normalize(folded) == folded, "Sample $index changed on the second pass")
        }
    }

    private companion object {
        const val FIRST_EPISODE = 1
        const val LAST_EPISODE = 6
        const val PER_EPISODE = 50
        const val SAMPLE = 300
    }
}
