package studio.script.compiler.check

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import studio.kernel.AssetId
import studio.kernel.TitleId
import studio.script.compiler.assets.ClipKind
import studio.script.model.OpeningFilm
import studio.script.model.TitleManifest

class FilmCheckTest {
    private val film = OpeningFilm(AssetId("intro"), AssetId("words"), AssetId("seen"))
    private val section = listOf("asset" to film.asset, "words" to film.words, "seen" to film.seen)
    private val source = FilmSource(ClipKind.FILM, 120_000, 12_000_000)

    private fun check(
        fields: List<Pair<String, AssetId>>? = section,
        movie: FilmSource? = source,
        words: Set<AssetId> = setOf(film.words),
        seen: Set<AssetId> = setOf(film.seen),
        refs: List<AssetId> = emptyList(),
    ) = checkFilm(fields, movie?.let { mapOf(film.asset to it) }.orEmpty(), words, seen, refs)

    @Test fun titleAcceptsBothExactLimits() {
        val result = check(section.reversed(), refs = listOf(AssetId("intro-2")))
        assertEquals(FilmCheck(film), result)
        val title = TitleManifest(TitleId("a"), "A", 1, 1, seasons = emptyList(), film = result.film)
        assertEquals(film, title.film)
    }

    @Test fun absencePreservesTheOldConstructorAndNeedsNoAssets() {
        val old = TitleManifest(TitleId("a"), "A", 1, 1, seasons = emptyList())
        val result = check(null, null, emptySet(), emptySet())
        assertEquals(FilmCheck(), result)
        assertNull(old.film)
        assertEquals(old, TitleManifest(TitleId("a"), "A", 1, 1, seasons = emptyList(), film = result.film))
    }

    @Test fun oneMillisecondOrOneByteOverAlreadyFails() {
        for (duration in listOf(120_001L, 121_000L, Long.MAX_VALUE)) {
            assertEquals(FilmCheck(error = "FILM_TOO_LONG"), check(movie = source.copy(durationMs = duration)))
        }
        for (bytes in listOf(12_000_001L, 13_000_000L, Long.MAX_VALUE)) {
            assertEquals(FilmCheck(error = "FILM_TOO_LARGE"), check(movie = source.copy(bytes = bytes)))
        }
    }

    @Test fun noQuestionBindingOrTrackCanSmuggleInTheFilm() {
        for (id in listOf(film.asset, film.words, film.seen)) {
            assertEquals("FILM_IS_NOT_EVIDENCE", check(refs = listOf(id)).error)
            assertEquals("FILM_IS_NOT_EVIDENCE", check(refs = listOf(AssetId("other"), id, id)).error)
        }
    }

    @Test fun bothTracksAreRequiredAndMustResolveToSeparateAssets() {
        assertEquals("CLIP_WORDS_MISSING", check(section.filterNot { it.first == "words" }).error)
        assertEquals("CLIP_SEEN_MISSING", check(section.dropLast(1)).error)
        assertEquals("CLIP_WORDS_MISSING", check(words = emptySet()).error)
        assertEquals("CLIP_SEEN_MISSING", check(seen = setOf(film.words)).error)
        val alias = section.dropLast(1) + ("seen" to film.words)
        assertEquals("CLIP_SEEN_MISSING", check(alias, seen = setOf(film.words)).error)
    }

    @Test fun refuseMissingEpisodeOnlyOrInvalidMovies() {
        for (item in listOf(null, source.copy(kind = ClipKind.CLIP), source.copy(durationMs = 0),
            source.copy(bytes = 0), source.copy(bytes = -1), source.copy(durationMs = -1))) {
            assertEquals(FilmCheck(error = "FILM_INVALID"), check(movie = item))
        }
    }

    @Test fun noEmptyDuplicateOrStoryFields() {
        for (bad in listOf(emptyList(), section.drop(1), section + ("pin" to AssetId("a")),
            section + ("flag" to AssetId("b")), section + section, section + ("asset" to AssetId("b")))) {
            assertEquals(FilmCheck(error = "FILM_INVALID"), check(bad))
        }
    }
}
