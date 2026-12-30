package studio.surfaces

import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import studio.kernel.ThreadId
import studio.media.video.api.ClipRole
import studio.media.video.api.PlaybackState
import studio.media.video.fake.FakePlayback
import studio.media.video.fake.FakeVideoEngine
import studio.script.model.story.FilmSize
import studio.script.model.story.FilmWords
import studio.surfaces.film.FilmMarks
import studio.surfaces.film.FilmPageState
import studio.surfaces.film.FilmPlace
import studio.surfaces.film.FilmPlaces
import studio.ui.phone.plugin.OpenFilm
import studio.ui.testkit.ShotConfig

/** The file of a film could not be read. He has its pictures and its words, and tries it once more on the same page. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
@Suppress("MagicNumber") // Frames of a made-up film and places on a small phone.
internal class FilmAgainTest : FilmConversation() {
    private val main get() = checkNotNull(engine.at(ClipRole.MAIN))

    private fun again() = button("Try the film again")

    /** A phone with a decoder. The film has run into its first words and stands there. */
    private fun failed(
        font: Float = 1f,
        phone: String? = null,
        play: FilmPhone.(left: Int) -> Unit,
    ) = conversation(font) {
        // Before the page opens: its window takes the size that it finds.
        if (phone != null) RuntimeEnvironment.setQualifiers(phone)
        engine.permit(1)
        touched()
        checkNotNull(button("Pause")).press()
        turn(2)
        val left = stands()
        assertNull("nothing is wrong yet", again())
        main.fail("NO_FILE")
        turn(3)
        play(left)
    }

    @Test
    fun whatCouldNotBeReadIsSaidAtOnceAndThePhoneIsNotToBlame() =
        failed { left ->
            assertTrue(says(ONCE))
            assertTrue("$left", left > 12)
            assertEquals(left, stands())
            assertTrue("the words of the film", says("The gate is open."))
            assertTrue("${again()?.boundsInRoot}", checkNotNull(again()).boundsInRoot.height >= 48)
            turn(200)
            assertTrue(says(ONCE))
            assertTrue(!says(PHONE))
        }

    /** Each turn of the screen between his touch and the answer shows the page as it was. */
    @Test
    fun aSecondFailureIsSaidAndNothingJumpsOrFlickers() =
        failed { left ->
            val first = main
            val place = checkNotNull(again()).boundsInRoot
            checkNotNull(again()).press()
            assertNotSame(first, main)

            fun same(words: String) =
                repeat(30) {
                    turn()
                    assertTrue("turn $it: ${page().map { node -> node.label }}", says(words))
                    assertEquals("turn $it", place, again()?.boundsInRoot)
                    assertEquals("turn $it", left, stands())
                }
            same(ONCE)
            for (count in 2..3) {
                main.fail("NO_FILE")
                turn(2)
                same("Tried $count times, the film did not run")
                assertTrue("the words of the film", says("The gate is open."))
                checkNotNull(again()).press()
            }
            val line = page().single { "Tried 3 times" in it.label }
            assertEquals(LiveRegionMode.Polite, line.config.getOrNull(SemanticsProperties.LiveRegion))
        }

    @Test
    fun aFilmThatCanBeReadNowStandsWhereHeWasAndRunsWhenHeSaysSo() =
        failed { left ->
            checkNotNull(again()).press()
            turn(2)
            main.attach()
            turn(5)
            assertNull("there is nothing to try", again())
            assertTrue(!says(ONCE))
            assertEquals(PlaybackState.Paused(left), runs())
            checkNotNull(button("Play")).press()
            turn(10)
            assertEquals(PlaybackState.Playing, runs())
            main.fail("NO_FILE")
            turn(3)
            assertTrue("it had run, so it is the first time again", says(ONCE))
        }

    /** He is in the middle of it. The pictures go on where the film was, and so does the film when it is there again. */
    @Test
    fun aFilmThatFailsWhileItRunsGoesOnInItsPictures() =
        conversation {
            engine.permit(1)
            touched()
            val left = stands()
            main.fail("NO_FILE")
            turn(30)
            // The player has failed and cannot say where the pictures are, so he stops them and looks.
            checkNotNull(button("Pause")).press()
            turn(1)
            val pictures = stands()
            assertTrue("$left, $pictures", pictures in left + 8..left + 16)
            checkNotNull(button("Play")).press()
            checkNotNull(again()).press()
            turn(30)
            assertEquals(PlaybackState.Playing, runs())
            assertTrue("$left, ${stands()}", stands() in left + 18..left + 32)
        }

    /** Without a decoder another try helps nobody: the sentence is about the phone, and there is no button. */
    @Test
    fun aPhoneThatCannotShowFilmsSaysThatAndOffersNothing() =
        conversation {
            touched()
            turn(200)
            assertTrue(says(PHONE))
            assertNull(again())
        }

    @Test
    fun aPhoneThatHasLostItsDecoderSaysThatInstead() =
        failed {
            engine.permit(0)
            checkNotNull(again()).press()
            turn(200)
            assertTrue(says(PHONE))
            assertTrue(!says(ONCE))
            assertNull(again())
        }

    /** The picture of a high film would take the whole height. */
    @Test
    fun aHighFilmInWhichNobodySpeaksLeavesRoomForTheSentence() =
        conversation(film = Yard.film.copy(size = FilmSize(240, 24, 1_080, 1_920), words = FilmWords())) {
            engine.permit(1)
            touched()
            main.fail("NO_FILE")
            turn(60)
            val line = page().single { it.label == ONCE }.boundsInRoot
            assertTrue("$line", line.height >= 12)
        }

    /** The question's page gives way to the plain list when its film fails. The conversation finds it standing. */
    @Test
    fun aFilmThatFailedInAnotherPageDoesNotRunByItself() {
        val places = FilmPlaces()
        val page = FilmPageState(FakeVideoEngine({ 0 }).open(Yard.clip).also { it.play() }, Yard.film)
        places.open(page)
        (page.playback as FakePlayback).fail("NO_FILE")
        page.stand()
        assertTrue("whoever goes on with it at once goes on", places[places.spotOf(Yard.film.id)].runs)
        places.close(page)
        assertTrue(!places[places.spotOf(Yard.film.id)].runs)
    }

    /** Of two messages with the same film a question means the one he saw last, and his marks go with him. */
    @Test
    fun aQuestionGoesOnWithTheMessageHeSawLast() {
        val places = FilmPlaces()

        fun look(
            message: Int?,
            leaves: Int,
            marks: FilmMarks? = null,
        ): FilmPlace {
            val spot = places.spotOf(Yard.film.id, message?.let { OpenFilm(ThreadId("nia"), it) })
            val found = places[spot]
            val page = FilmPageState(FakeVideoEngine({ 0 }).open(Yard.clip), Yard.film, found)
            places.open(page, spot)
            page.go(leaves)
            marks?.let { page.marks = it }
            places.close(page, spot)
            return found
        }
        assertEquals(0, look(null, leaves = 10).frame)
        assertEquals("nobody has opened a message yet", 10, look(1, leaves = 20).frame)
        assertEquals("the same film sent again begins anew", 0, look(2, leaves = 30).frame)
        val half = FilmMarks(question = 0, from = 12)
        assertEquals(30, look(null, leaves = 40, half).frame)
        assertEquals("it was done to this message", 40, look(2, leaves = 50).frame)
        assertEquals("and to no other", 20, look(1, leaves = 60).frame)
        assertEquals(60 to half, look(null, leaves = 70).run { frame to marks })
    }

    @Test
    fun withTheLargestLettersOnTheSmallestPhoneHeReachesEverything() =
        failed(ShotConfig.ACCESSIBLE_FONT, "w360dp-h568dp-mdpi") {
            checkNotNull(again()).press()
            main.fail("NO_FILE")
            for (list in listOf(false, true)) {
                if (list) checkNotNull(button("See it as a list")).press()
                turn(60)
                assertTrue(says("Tried 2 times, the film did not run"))
                val strip = page().filter { SemanticsActions.SetProgress in it.config }
                assertEquals(if (list) 0 else 1, strip.size)
                val hands = listOf("Back", "Try the film again", "One frame back", "See it as a list")
                for (one in hands.map { checkNotNull(button(it)) { it } } + strip) {
                    val place = one.boundsInRoot
                    val whole = place.top >= 0 && place.bottom <= LOW && place.right <= 360 && place.height >= 48
                    assertTrue("${one.said} $place", whole)
                }
                val picture = page().first { it.said == "Play" }.boundsInRoot
                assertTrue("$picture", picture.height > if (list) 90 else 120)
            }
        }

    private companion object {
        const val ONCE = "The film did not run. These are pictures from it"
        const val PHONE = "This phone shows pictures in place of the film"

        /** The lowest line of a small phone, and one line more for how a page is rounded while it grows. */
        const val LOW = 569
    }
}
