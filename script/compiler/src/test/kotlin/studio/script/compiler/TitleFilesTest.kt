package studio.script.compiler

import studio.kernel.Hash
import studio.testkit.Fixtures
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals

internal class TitleFilesTest {
    @Test
    fun ownerDigestsMatchEveryByteInEpisodeOrder() {
        val season = Fixtures.repoRoot().resolve("titles/tareekh/seasons/s1")
        val actual =
            (FIRST..LAST).joinToString("\n", postfix = "\n") { number ->
                val file = season.resolve("e$number.txt")
                val digest = Hash.sha256(Files.readAllBytes(file))
                "${digest.hex}  ${file.fileName}"
            }
        assertEquals(Files.readString(season.resolve("SHA256SUMS")), actual)
    }

    private companion object {
        const val FIRST = 1
        const val LAST = 6
    }
}
