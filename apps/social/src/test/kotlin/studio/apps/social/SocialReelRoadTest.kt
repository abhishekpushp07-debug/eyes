package studio.apps.social

import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.apps.social.reel.ReelSamples
import studio.engine.social.Social
import studio.media.video.api.ClipRole
import studio.media.video.api.PlaybackState
import studio.media.video.fake.FakeVideoEngine
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.story.Comment
import studio.script.model.story.FilmDef
import studio.script.model.story.Reel
import studio.script.model.story.SocialTable
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** A reel in the running app: from the feed into it, a picture of it kept, to the comments and back to the same picture. */
@Suppress("MagicNumber")
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK], qualifiers = "w360dp-h640dp-mdpi")
internal class SocialReelRoadTest {
    private val film = ReelSamples.film()
    private val reel = Reel("visit", lineAt(1), film.id, film.stills.poster, "A man crosses the room")
    private val pack = pack(listOf(film))

    private fun pack(sheets: List<FilmDef>) =
        evening(
            Op.Enter(OpContext.InThread(pond)),
            say(ann, VISIT, 20),
            say(ben, ASKS, 21),
            say(ann, BOAT, 22),
            say(me, "Sleep well", 23),
            Op.Lock("Night", true),
            social = SocialTable(reel = listOf(reel), comment = listOf(Comment(lineAt(2), on = "visit", id = "asks"))),
            films = listOf(film),
            sheets = sheets,
        )

    private fun evening(
        video: FakeVideoEngine? = null,
        pack: EpisodePack = this.pack,
        check: RunningPhone.() -> Unit,
    ) = played(pack, video = video) {
        turnTo(OpContext.InApp(square))
        assertTrue(sees("Square") && sees(BOAT))
        check()
    }

    private fun RunningPhone.kept() = Social.frames(frame, view().line)

    private fun RunningPhone.view() =
        Social
            .feed(frame, square)
            .entries
            .filterIsInstance<Social.PostView>()
            .single { it.id == "visit" }

    @Test
    fun aPictureOfItIsKeptAndFoundAgainFromTheComments() =
        evening {
            touch(VISIT)
            assertFalse(sees(BOAT))
            repeat(3) { touch(ON) }
            touch(KEEP)
            assertEquals(setOf(3), kept())
            assertFalse(view().line.kept, "a picture is not the post")
            touch(ON)
            touch("1 comment")
            assertTrue(sees("Comments") && sees(ASKS))
            touch("Back")
            assertTrue(sees("0:00.16") && sees(KEEP), "back at the picture he left: ${screen.said()}")
            touch("One frame back")
            touch("Let go")
            assertEquals(emptySet(), kept())
            touch("Back")
            assertTrue(sees("Square"))
        }

    @Test
    fun aLinkLeadsToTheLastPictureHeKeptAndACommentToWhatPeopleWrote() =
        evening {
            val row = row(VISIT)
            follow(pond, row)
            assertTrue(sees("0:00.00"), "none is kept yet: ${screen.said()}")
            repeat(2) {
                touch(ON)
                touch(KEEP)
            }
            follow(null, null)
            assertTrue(sees("Square"))
            follow(pond, row)
            assertTrue(sees("0:00.08") && sees("Let go"), "${screen.said()}")
            follow(
                pond,
                view()
                    .comments
                    .single()
                    .line.place.seq,
            )
            assertTrue(sees("Comments") && sees(ASKS))
        }

    /** Nobody could go through it, so it does not pretend: it is its poster, its words and what people wrote. */
    @Test
    fun aReelWithoutItsStillsIsAPosterWithWords() =
        evening(pack = pack(emptyList())) {
            touch(VISIT)
            assertTrue(sees(VISIT) && sees("1 comment"), "${screen.said()}")
            assertFalse(sees(ON) || sees(KEEP))
        }

    @Test
    fun theOnePlayerOfThePhoneShowsIt() {
        val video = FakeVideoEngine({ 0L }, 1)
        evening(video) {
            assertNull(video.at(ClipRole.MAIN))
            touch(VISIT)
            assertEquals(PlaybackState.Playing, assertNotNull(video.at(ClipRole.MAIN)).state.value)
            touch("Back")
            assertNull(video.at(ClipRole.MAIN), "nothing plays behind the feed")
        }
    }

    private companion object {
        const val VISIT = "Look who came by tonight"
        const val ASKS = "Who is that?"
        const val BOAT = "The last boat is the best one"
        const val ON = "One frame on"
        const val KEEP = "Keep this frame"
    }
}
