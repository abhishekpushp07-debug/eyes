package studio.surfaces

import android.os.SystemClock
import kotlinx.collections.immutable.persistentSetOf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.engine.query.FilmQuestion.Ask
import studio.engine.world.Item
import studio.kernel.AssetId
import studio.kernel.ThreadId
import studio.media.video.api.ClipRole
import studio.media.video.fake.FakeVideoEngine
import studio.script.model.ir.Body
import studio.script.model.ir.OpContext
import studio.script.model.story.FilmDef
import studio.surfaces.film.FilmAnswer
import studio.surfaces.film.FilmMarks
import studio.surfaces.film.FilmMemory
import studio.surfaces.film.FilmPageState
import studio.surfaces.film.FilmPlace
import studio.surfaces.film.FilmSpot
import studio.ui.phone.plugin.OpenFilm

/**
 * Android gives what the app has saved to a newer app too. What an older build wrote may have another shape, and a film of
 * then may be gone or shorter. What makes no sense is laid aside and the evening opens (law 8), or he would come back
 * into the same crash at every start.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
@Suppress("MagicNumber") // Frames of a made-up film.
internal class FilmWrittenTest : FilmConversation() {
    private val films = listOf(Yard.film, Yard.second)
    private val clock = WallSample.clock(3)

    private fun played(film: FilmDef) =
        FakeVideoEngine(SystemClock::uptimeMillis, 0).open(Yard.clip, ClipRole.MAIN).let { player ->
            { place: FilmPlace -> FilmPageState(player, film, place) }
        }

    /** What stands there after an evening with two films, a marked stretch, an open message and a wall. */
    private fun written(): List<Any?> {
        val memory = FilmMemory()
        for ((at, film) in films.withIndex()) {
            val spot = FilmSpot(film.id, OpenFilm(ThreadId("nia"), at + 1))
            val page = played(film)(FilmPlace(90, marks = FilmMarks(4, 60, 80)))
            memory.places.open(page, spot)
            memory.places.close(page, spot)
        }
        memory.open = OpenFilm(ThreadId("nia"), 1)
        memory.list.chosen = true
        memory.wall(clock, 6).apply {
            set(wall.feeds[1], 60_000)
            bring(wall.feeds[2])
            go(90_000)
        }
        return memory.save()
    }

    /** He comes back into it: every film opens, every mark is looked at, and the wall is asked about twice. */
    private fun opens(saved: List<*>): FilmMemory {
        val memory = FilmMemory()
        memory.load(saved)
        for (film in films) {
            val page = played(film)(memory.places[memory.places.spotOf(film.id)])
            assertTrue("${page.frame}", page.frame in 0 until film.size.frames)
            val near = page.zoom.fit(3f)
            assertTrue("$near", near.scale in 1f..3f && near.middle.x in 0f..1f && near.middle.y in 0f..1f)
            for (question in listOf(4, -1, Int.MAX_VALUE)) {
                val answer = FilmAnswer(page, persistentSetOf(Ask.STRETCH, Ask.THING), question)
                answer.pointed()
                answer.show()
            }
        }
        for (question in listOf(6, 7)) assertTrue(memory.wall(clock, question).place in clock.places)
        memory.save()
        return memory
    }

    /** This value cut short, with a part gone, with a strange thing in each of its places, and strange itself. */
    private fun broken(value: Any?): List<Any?> =
        STRANGE +
            when (value) {
                is List<*> -> {
                    value.indices.map { value.take(it) } + value.indices.map { value - value[it] } + listOf(value + 7) +
                        value.indices.flatMap { at ->
                            broken(value[at]).map { value.take(at) + it + value.drop(at + 1) }
                        }
                }

                is Map<*, *> -> {
                    value.keys.flatMap { key -> broken(value[key]).map { value + (key to it) } } +
                        STRANGE.map { mapOf(it to value.values.first()) }
                }

                else -> {
                    emptyList()
                }
            }

    @Test
    fun whateverAnOlderBuildWroteTheEveningOpens() {
        val whole = written()
        opens(whole)
        val all = broken(whole).filterIsInstance<List<*>>()
        assertTrue("${all.size}", all.size > 400)
        val crashes =
            all.mapNotNull { saved ->
                runCatching { opens(saved) }.exceptionOrNull()?.let { "$it\n  $saved" }
            }
        assertEquals(crashes.take(5).joinToString("\n"), 0, crashes.size)
    }

    /** One film that cannot be read takes neither the other with it nor the wall. */
    @Test
    fun whatCanStillBeReadIsKept() {
        val (chosen, thread, seq, places, walls) = written()
        val memory = opens(listOf(chosen, thread, seq, listOf(listOf("yard")) + (places as List<*>).drop(1), walls))
        assertEquals(90, memory.places[FilmSpot(Yard.second.id, OpenFilm(ThreadId("nia"), 2))].frame)
        assertEquals(OpenFilm(ThreadId("nia"), 1) to true, memory.open to memory.list.chosen)
        assertEquals(60_000L, memory.wall(clock, 6).run { clock.shift(wall.feeds[1]) })
        assertNull(opens(listOf(chosen, thread, "first", places, walls)).open)
    }

    /** The film of then had more pictures, and the question another thing in it. */
    @Test
    fun aPlaceBehindTheEndOfAShorterFilmIsItsLastPicture() {
        val marks = FilmMarks(4, 60, 9_000, film = AssetId("gone"))
        val page = played(Yard.film)(FilmPlace(9_000, marks = marks))
        assertEquals(Yard.film.size.frames - 1, page.frame)
        val answer = FilmAnswer(page, persistentSetOf(Ask.STRETCH, Ask.THING), 4)
        assertNull("half of a stretch is no answer", answer.pointed())
    }

    /** The message is there and its film is not. An empty page over the conversation would tell him nothing. */
    @Test
    fun aMessageWhoseFilmThisBuildDoesNotHaveIsNotOpened() =
        conversation {
            val rows =
                session.state.value.view
                    .items(OpContext.InThread(ThreadId("nia")))
            val shown = rows.filterIsInstance<Item.Bubble>()
            val lost = shown.single { (it.body as? Body.Media)?.assets == listOf(AssetId("lost")) }
            for (ended in listOf(false, true)) {
                door().open = OpenFilm(ThreadId("nia"), lost.seq)
                comesAgain(ended)
                assertFalse("ended: $ended", seen())
                assertNull(door().open)
            }
            touched()
            assertTrue(page().isNotEmpty())
        }

    private companion object {
        val STRANGE: List<Any?> =
            listOf(null, "", "x", -1, Int.MAX_VALUE, -1L, Long.MAX_VALUE, Float.NaN, -1f, 1e30f, true) +
                listOf(emptyList<Any>(), listOf("x"), listOf(1, 2, 3, 4, 5), emptyMap<Any, Any>(), mapOf("x" to 1))
    }
}
