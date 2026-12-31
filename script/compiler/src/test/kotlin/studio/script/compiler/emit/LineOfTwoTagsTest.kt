package studio.script.compiler.emit

import studio.script.compiler.FilmText
import studio.script.compiler.FilmTitle
import studio.script.model.ir.AssetRef
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

/** A line of the script may carry several pictures and films. Each bubble asks for its own file. */
internal class LineOfTwoTagsTest {
    private val good = AssetRecord("own work", standIn = false)

    @Test
    fun eachBubbleHasItsOwnFile() {
        val title = title("[photo] [video loop] [2 photos]", "\"sea\", \"gate\", \"roof\", \"yard\"")
        assertEquals(listOf("sea", "gate", "roof", "yard"), title.shown().map { it.id })
    }

    /** The block names two of four. The others are found by the place of their line, and no two share a file. */
    @Test
    fun whatNobodyNamesIsCountedByItsKind() {
        val names = title("[photo] [voice note, 0.04] [photo] [voice note, 0.05]", "\"sea\", \"told\"").shown()
        assertEquals(listOf("sea", "told", "image-e1-l3-2", "voice-e1-l3-2"), names.map { it.id })
        assertEquals(listOf("image", "voice", "image", "voice"), names.map { it.kind })
    }

    /** The film of the second bubble is the second name, and it has no row. That the first is a photo says nothing. */
    @Test
    fun aFilmBesideAPhotoAsksForItsRow() {
        val title = title("[photo] [video, 0.10]", "\"sea\", \"yard\"")
        assertEquals(listOf("sea" to "image", "yard" to "clip"), title.shown().map { it.id to it.kind })
        val yard = title.needs().single { it.id == "yard" }
        assertEquals(setOf(Lack.FILE, Lack.ROW), yard.lacks)
    }

    /** A line that names a picture of the film instead of the film shows no film, whatever row has that picture. */
    @Test
    fun thePosterOfAFilmIsNotTheFilm() {
        val title = FilmTitle(FilmText.STORY, FilmText.bind())
        val named = title.change("assets = [\"gate\"]", "assets = [\"gate-poster\"]")
        val asked = named.needs().single { it.kind == "clip" && it.id == "gate-poster" }
        assertEquals(setOf(Lack.FILE, Lack.ROW), asked.lacks)
    }

    private fun title(
        tags: String,
        names: String,
    ) = FilmTitle("@ Brae\n17:14 Brae: $tags\n", bound(names))

    private fun bound(names: String) = "[[art]]\nat = 'message(brae, 17:14, \"[photo\")'\nassets = [$names]\n"

    private fun FilmTitle.packs() =
        assertNotNull(Placeholders.resolve(source, season(), AssetManifest.collect(source)).getOrNull())

    private fun FilmTitle.shown(): List<AssetRef> =
        packs()
            .single()
            .header.assetRefs
            .filter { it.op != null }

    private fun FilmTitle.needs() = Missing(AssetManifest.collect(source)) { good }.needs(listOf(season()), packs())
}
