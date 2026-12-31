package studio.script.cli

import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import studio.kernel.SourceRef
import studio.script.cli.story.Places
import kotlin.io.path.createDirectories
import kotlin.io.path.writeText
import kotlin.test.assertEquals

/** A question knows its file by its name. From the words on that line comes its mark, and the mark is what she answered. */
class PlacesTest {
    @get:Rule val temporary = TemporaryFolder()

    /** When the second season begins, what she has said about the first one still holds. */
    @Test
    fun aNameAloneIsOfTheLastSeasonAndElseOfTheOneThatHasIt() {
        val title = temporary.newFolder().toPath()
        title.resolve("title.toml").writeText("the list")
        for ((season, names) in mapOf("s1" to listOf("e1.txt", "e2.txt"), "s2" to listOf("e1.txt"))) {
            val folder = title.resolve("seasons/$season").createDirectories()
            for (name in names) folder.resolve(name).writeText("\n$season $name\r\n")
        }
        val places = Places(title, "s2")

        fun line(file: String) = places.line(SourceRef(file, 2))
        assertEquals("s2 e1.txt", line("e1.txt"))
        assertEquals("s1 e2.txt", line("e2.txt"))
        assertEquals("s1 e1.txt", line("seasons/s1/e1.txt"))
        assertEquals("the list", places.line(SourceRef("title.toml", 1)))
        assertEquals(null, line("title.toml"))
        assertEquals(null, line("e3.txt"))
    }
}
