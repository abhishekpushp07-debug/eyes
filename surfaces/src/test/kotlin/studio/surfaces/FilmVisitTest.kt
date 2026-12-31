package studio.surfaces

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.core.graphics.Insets
import androidx.core.view.WindowInsetsCompat
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowDialog
import studio.engine.session.Intent
import studio.engine.vm.Input
import studio.kernel.StoryClock
import studio.kernel.StoryDate
import studio.kernel.StoryInstant
import studio.media.video.api.ClipRole
import studio.media.video.api.PlaybackState
import studio.script.model.ir.SayMeta

/** He touches a film in the conversation: how it opens, stands, comes back, and what takes it away. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
@Suppress("MagicNumber") // Frames of a made-up film and places on a small phone.
internal class FilmVisitTest : FilmConversation() {
    @Test
    fun aCallInTheMiddleFindsItStandingAndLeavesItSo() =
        conversation {
            touched()
            assertEquals(PlaybackState.Playing, runs())
            called(true)
            turn(5)
            val rests = runs()
            assertTrue("$rests", rests is PlaybackState.Paused && rests.frame > 0)
            turn(60)
            called(false)
            turn(60)
            assertEquals(rests, runs())
            checkNotNull(button("Play")).press()
            turn(5)
            assertEquals(PlaybackState.Playing, runs())
        }

    /** It grows out of the picture that he touched. */
    @Test
    fun itComesOutOfItsPictureAndDoesNotJump() =
        conversation {
            films().first().press()
            turn(2)
            val small = checkNotNull(button("Back")).boundsInRoot.width
            turn(60)
            assertTrue("$small", small < 48)
            assertEquals(48f, checkNotNull(button("Back")).boundsInRoot.width)
        }

    /** The way back does not lie under the camera of a phone, and the buttons not under its own bar. */
    @Test
    fun itsButtonsKeepClearOfTheEdgesOfThePhone() =
        conversation {
            touched()
            val edges =
                WindowInsetsCompat
                    .Builder()
                    .setInsets(WindowInsetsCompat.Type.systemBars(), Insets.of(0, 40, 0, 48))
                    .setInsets(WindowInsetsCompat.Type.displayCutout(), Insets.of(0, 40, 0, 0))
                    .build()
            val window = checkNotNull(ShadowDialog.getLatestDialog().window).decorView
            window.dispatchApplyWindowInsets(edges.toWindowInsets())
            turn(10)
            val back = checkNotNull(button("Back")).boundsInRoot
            assertTrue("$back", back.top >= 40)
            val stop = page().last { it.said == "Pause" }.boundsInRoot
            assertTrue("$stop", stop.bottom <= 640 - 48)
        }

    /** The evening is over, and nothing lies over its end. */
    @Test
    fun theEndOfTheEveningTakesTheFilmAway() {
        lockEnds = true
        conversation {
            sends()
            touched()
            session.intent(Intent.Play(Input.Send))
            repeat(3) {
                settle()
                turn(30)
            }
            assertNull(opened())
            assertTrue("${page().map { it.said }}", page().isEmpty())
            assertNull(engine.at(ClipRole.MAIN))
        }
    }

    /** Under the lock nobody sees it or hears it, and behind it the film stands where it was. */
    @Test
    fun aLockOfTheStoryLaysTheFilmAsideAndNothingRunsByItself() =
        conversation {
            sends()
            touched()
            assertEquals(PlaybackState.Playing, runs())
            session.intent(Intent.Play(Input.Send))
            repeat(3) {
                settle()
                turn(30)
            }
            assertTrue(session.state.value.director.locked)
            val rests = runs()
            assertTrue("$rests, ${opened()}", rests is PlaybackState.Paused && rests.frame > 0)
            assertFalse("he sees it over the lock", seen())
            session.intent(Intent.Unlock())
            settle()
            turn(60)
            assertFalse(session.state.value.director.locked)
            assertTrue("the film is gone", seen())
            assertEquals(rests, runs())
            checkNotNull(button("Play")).press()
            turn(5)
            assertEquals(PlaybackState.Playing, runs())
        }

    /** He turns the phone while he watches. The film is there again where it was, and nothing runs that he has not touched. */
    @Test
    fun afterTheWindowWasBuiltAnewTheFilmIsStillOpen() =
        conversation {
            touched()
            checkNotNull(button("Pause")).press()
            turn(2)
            val left = checkNotNull(engine.at(ClipRole.MAIN)).frame()
            comesAgain(ended = true)
            assertTrue("the film is gone", page().isNotEmpty())
            assertEquals(PlaybackState.Paused(left), runs())
        }

    /** The file could not be read this time. He goes back and touches it once more, and then it runs. */
    @Test
    fun aFilmThatFailedIsTriedAgainWhenHeOpensItAgain() =
        conversation {
            touched()
            val first = checkNotNull(engine.at(ClipRole.MAIN))
            first.fail("NO_FILE")
            turn(120)
            assertTrue("${page().map { it.label }}", says("The film did not run. These are pictures from it"))
            checkNotNull(button("Back")).press()
            turn(60)
            assertTrue(page().isEmpty())
            touched()
            val second = checkNotNull(engine.at(ClipRole.MAIN))
            assertTrue(second !== first)
            button("Play")?.press()
            turn(5)
            assertEquals(PlaybackState.Playing, runs())
        }

    /** What he needs to leave, to stop it and to look for a place, each as high as a finger. */
    @Test
    fun withTheLargestLettersOnTheSmallestPhoneEverythingIsInReach() =
        conversation(font = 2f) {
            RuntimeEnvironment.setQualifiers("w360dp-h568dp-mdpi")
            touched()
            turn(200)
            val hands = listOf("Back", "One frame back", "See it as a list").map { checkNotNull(button(it)) }
            val stops = page().filter { it.said == "Pause" }
            assertEquals("the picture itself and the button", 2, stops.size)
            for (one in hands + stops + page().single { SemanticsActions.SetProgress in it.config }) {
                val place = one.boundsInRoot
                val whole = place.top >= 0 && place.bottom <= LOW && place.right <= 360 && place.height >= 48
                assertTrue("${one.said} $place", whole)
            }
            assertTrue("${stops.first().boundsInRoot}", stops.first().boundsInRoot.height > 180)
        }

    /** Whoever cannot follow the picture says so once. */
    @Test
    fun aFilmThatHeReadsAsAListIsAListTheNextTimeToo() =
        conversation {
            touched()
            checkNotNull(button("See it as a list")).press()
            turn(5)
            checkNotNull(button("Back")).press()
            turn(60)
            touched()
            assertEquals(true, checkNotNull(button("See it as a list")).config[SemanticsProperties.Selected])
        }

    /** He laid it out in the evening, and at night it went by itself. The picture shows a clock for that, the reader says it. */
    @Test
    fun oneThatWentByItselfSaysSo() =
        conversation(meta = SayMeta(setAt = StoryInstant(StoryDate(2031, 10, 7), StoryClock(1_200)))) {
            val said = films().first().said
            assertTrue(said, "Sent by itself at 22:41" in said)
        }

    /** Nobody speaks in it, so its page has no words, and a finger finds it all the same. */
    @Test
    fun aFilmInWhichNobodySpeaksIsTouchedLikeAnyOther() =
        conversation {
            sends()
            films().last().press()
            turn(60)
            assertEquals(PlaybackState.Playing, runs())
            checkNotNull(button("Pause")).press()
            turn(5)
            assertTrue("${runs()}", runs() is PlaybackState.Paused)
        }

    private companion object {
        /** The lowest line of a small phone, and one line more for how a page is rounded while it grows. */
        const val LOW = 569
    }
}
