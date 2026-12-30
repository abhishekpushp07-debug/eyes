package studio.script.compiler.bind

import org.junit.Test
import studio.script.compiler.CompileOptions
import studio.script.compiler.emit.AssetFacts
import studio.script.compiler.emit.AssetFile
import studio.script.compiler.emit.AssetManifest
import studio.script.compiler.emit.Emitter
import studio.script.model.story.Credits
import kotlin.test.assertEquals
import kotlin.test.assertTrue

internal class CreditsReaderTest {
    private fun title(vararg changes: Pair<String, String>) =
        WrittenTitle("p73").write(FILE, WRITTEN).change(FILE, *changes)

    private fun found(
        title: WrittenTitle,
        release: Boolean = false,
        vararg files: String = arrayOf(BRAE, LODD, SONG, ICON),
    ): List<String> {
        val assets = files.map { AssetFile("assets/$it", "sound", SIZE, it, AssetFacts()) }
        val options = CompileOptions(release = release)
        return Emitter
            .prepare(title.source, options, AssetManifest(assets, emptySet(), emptyList()))
            .compilation.problems
            .filter {
                it.ref
                    ?.file
                    .orEmpty()
                    .endsWith(FILE)
            }.map { "${it.severity.name.first()} ${it.shown()}" }
    }

    @Test
    fun theRollIsTheOrderOfTheFile() {
        val rolls = WrittenTitle("p73").season().episodes.map { Credits.TABLE.of(it.pack) }
        assertEquals(listOf(null, null, null), rolls.dropLast(LATE))
        val roll = rolls.takeLast(LATE).distinct().single()
        val said =
            roll?.sections?.map { own ->
                "${own.title}: ${own.lines.joinToString(" | ") { "${it.name}, ${it.role}" }}"
            }
        assertEquals(ROLL, said)
    }

    @Test
    fun aCompleteBookHasNothingToSay() = assertEquals(emptyList(), found(title(), release = true))

    /** Many files of one evening are one gap. In a release a gap is a fault. */
    @Test
    fun aFileThatNobodyCoversIsNamed() {
        val files = arrayOf(BRAE, LODD, SONG, ICON, "voice/e1/fenn-01.opus", "voice/e1/fenn-02.opus", "cover.webp")
        val said =
            listOf(
                "credits.toml:4 Nobody is named for voice/e1/fenn-01.opus and 1 more in voice/e1. $ADVICE",
                "credits.toml:4 Nobody is named for cover.webp. $ADVICE",
            )
        assertEquals(said.map { "W $it" }, found(title(), files = files))
        assertEquals(said.map { "E $it" }, found(title(), release = true, files = files))
    }

    @Test
    fun aNameThatIsMissingMayStayInADraftOnly() {
        val title = title("Ada Brook" to " ")
        val said = "credits.toml:8 The name is still missing: Brae"
        assertEquals(listOf("W $said"), found(title))
        assertEquals(listOf("E $said"), found(title, release = true))
        val roll =
            Credits.TABLE.of(
                title
                    .season()
                    .episodes
                    .last()
                    .pack,
            )
        assertEquals(listOf("Ion Pell", "The Depot Quartet"), roll?.sections?.flatMap { it.lines }?.map { it.name })
    }

    /** The voices may not be there yet, so it is a warning in a release too. */
    @Test
    fun aPatternThatCoversNothingIsNamed() {
        val title = title("lodd-*" to "todd-*", "icons/*" to "icon/*")
        val said =
            listOf(
                "W credits.toml:2 No file is called like \"icon/*\"",
                "W credits.toml:15 No file is called like \"voice/*/todd-*\"",
            )
        assertEquals(said, found(title, files = arrayOf(BRAE, SONG)))
        assertEquals(said, found(title, release = true, files = arrayOf(BRAE, SONG)))
    }

    /** A heading with nobody below it would be a gap in the roll. */
    @Test
    fun aSectionWithoutANameStaysOut() {
        val season = title("The Depot Quartet" to "").season()
        val roll = Credits.TABLE.of(season.episodes.last().pack)
        assertEquals(listOf("Voices"), roll?.sections?.map { it.title })
    }

    /** A draft may be without the book. In a release somebody has to stand for every file. */
    @Test
    fun aReleaseWithoutTheBookNamesNobody() {
        val bare = WrittenTitle("p73").remove(FILE)
        assertEquals(emptyList(), found(bare))
        assertEquals(listOf("E $MISSING"), found(bare, release = true, files = arrayOf(SONG)))
        assertEquals(emptyList(), found(bare, release = true, files = emptyArray()))
    }

    /** Only the end of a season shows the names. A title without one hears of it and is released all the same. */
    @Test
    fun aReleaseThatShowsNoNamesIsOnlyWarned() {
        val endless = WrittenTitle("p73").remove(FILE).remove("book/endings.toml")
        assertEquals(emptyList(), found(endless))
        assertEquals(listOf("W $MISSING"), found(endless, release = true, files = arrayOf(SONG)))
        val gaps = title().remove("book/endings.toml")
        val said = "E credits.toml:4 Nobody is named for cover.webp. $ADVICE"
        assertEquals(listOf(said), found(gaps, release = true, files = arrayOf(BRAE, LODD, SONG, ICON, "cover.webp")))
    }

    /** A slip in the book has its own fault. A release says no more about it than a draft. */
    @Test
    fun aBookThatNobodyCanReadIsNotCalledMissing() {
        val slip = title("title = \"Music\"" to "titel = \"Music\"")
        assertTrue(found(slip).isNotEmpty())
        assertEquals(found(slip), found(slip, release = true))
    }

    private companion object {
        const val FILE = "book/credits.toml"
        const val SIZE = 9L
        const val LATE = 2
        const val BRAE = "voice/e1/brae-01.opus"
        const val LODD = "voice/e2/lodd-01.opus"
        const val SONG = "music/last.opus"
        const val ICON = "icons/bus.webp"
        const val ADVICE = "Let a line cover it, or write it under ours"
        const val MISSING = "credits.toml:1 Nobody is named for music/last.opus. $ADVICE"
        val ROLL =
            listOf(
                "Voices: Ada Brook, Brae | Ion Pell, Lodd",
                "Music: The Depot Quartet, The song of the last stop",
                "Pictures: Wilhelmina Featherstonehaugh-Cholmondeley of the Society for the Preservation of " +
                    "Omnibuses and their Timetables, null",
            )
        val WRITTEN =
            """
            # Everything has somebody who made it.
            ours = ["icons/*"]

            [[section]]
            title = "Voices"

            [[section.line]]
            name = "Ada Brook"
            role = "Brae"
            covers = ["voice/*/brae-*"]

            [[section.line]]
            name = "Ion Pell"
            role = "Lodd"
            covers = ["voice/*/lodd-*"]

            [[section]]
            title = "Music"

            [[section.line]]
            name = "The Depot Quartet"
            covers = ["music/*"]
            """.trimIndent()
    }
}
