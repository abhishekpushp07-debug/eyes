package studio.engine.social

import kotlinx.coroutines.CoroutineDispatcher
import studio.engine.director.Composing
import studio.engine.director.Notice
import studio.engine.director.Pace
import studio.engine.director.ReadyToSend
import studio.engine.session.Intent
import studio.engine.session.SessionState
import studio.engine.session.TitleSession
import studio.kernel.ThreadId
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.testkit.VirtualDirector
import kotlin.coroutines.ContinuationInterceptor
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** The feed stands open, the story runs in a real session, and the player touches nothing. */
@Suppress("MagicNumber")
internal class SocialAttendTest {
    private val evening =
        pack(
            1,
            listOf(
                Op.Enter(OpContext.InThread(pond)),
                say("Home by nine", day(1, 20)),
                Op.Enter(OpContext.InThread(lake)),
                say("Who is still up?", day(1, 21), bo),
                Op.Enter(OpContext.InThread(pond)),
                say("Me", day(1, 22)),
                Op.Enter(OpContext.InThread(talk)),
                say("Did you see it?", day(1, 23), bo),
                Op.Lock("Night", true),
            ),
        )

    private fun play(check: Evening.() -> Unit) {
        val time =
            VirtualDirector(
                { scope, clock ->
                    val dispatcher = scope.coroutineContext[ContinuationInterceptor] as CoroutineDispatcher
                    TitleSession(scope, villageTitle, evening, clock, dispatcher = dispatcher)
                },
                { it.state },
            )
        time.use { Evening(it).check() }
    }

    /** Sends as the screen does, once for each new answer it gets. */
    private class Evening(
        val time: VirtualDirector<TitleSession, SessionState>,
    ) {
        private var last: Intent? = null
        val sent = mutableListOf<Intent>()
        val now get() = time.director.state.value

        fun tell(intent: Intent) {
            time.director.intent(intent)
            time.advanceUntilIdle()
        }

        fun openFeed() {
            time.observe(time.director.state) { frame ->
                val next = Social.attend(frame, square)
                if (next == last) return@observe
                last = next
                next?.let {
                    sent.add(it)
                    time.director.intent(it)
                }
            }
            tell(Intent.Focus(OpContext.InApp(square)))
        }

        fun said() = Social.feed(now, square).entries.mapNotNull { (it as? Social.PostView)?.words }

        fun begin() {
            tell(Intent.SetPace(Pace.FAST))
            tell(Intent.Unlock())
        }
    }

    @Test
    fun theFeedTakesThePostsOfAllItsPagesAndLeavesTheChatAlone() =
        play {
            begin()
            openFeed()
            assertEquals(listOf("Me", "Who is still up?", "Home by nine", "Last winter"), said())
            assertEquals(3, now.view.revealed, "the message in the chat waits for the player")
            assertEquals(
                OpContext.InThread(talk),
                now.director.notices
                    .map(Notice::context)
                    .single(),
            )
            assertEquals(0, Social.unread(now, square))
            assertNull(Social.attend(now, square))
        }

    @Test
    fun withoutTheFeedInFrontNothingIsTaken() =
        play {
            begin()
            assertNull(Social.attend(now, square))
            assertEquals(0, now.view.revealed)
            tell(Intent.Focus(OpContext.InApp(chat)))
            assertNull(Social.attend(now, square))
            openFeed()
            assertEquals(3, now.view.revealed)
            assertTrue(sent.none { (it as? Intent.Focus)?.ctx == OpContext.InThread(talk) })
        }

    @Test
    fun aPageThatWasOpenedByItsNoticeIsReadLikeTheOthers() =
        play {
            begin()
            tell(Intent.Focus(OpContext.InThread(pond)))
            assertEquals(1, Social.unread(now, square))
            openFeed()
            assertEquals(0, Social.unread(now, square))
            assertEquals(setOf(pond, lake), sent.mapNotNull { (it as? Intent.Read)?.thread }.toSet<ThreadId>())
        }

    /** Turning to another page would take the half-written words out of his hands. */
    @Test
    fun theFeedDoesNotTurnAwayFromWhatHeIsWriting() =
        play {
            begin()
            for (page in listOf(pond, lake, pond)) tell(Intent.Focus(OpContext.InThread(page)))
            tell(assertNotNull(Social.attend(now, square)))
            assertEquals(Intent.Focus(OpContext.InThread(lake)), Social.attend(now, square))
            val here = OpContext.InThread(pond)
            val writing = now.director.copy(composing = Composing(here, "Good n", 6))
            val written = now.director.copy(ready = ReadyToSend(here, "Good night"))
            for (director in listOf(writing, written)) assertNull(Social.attend(now.copy(director = director), square))
        }

    @Test
    fun whatWasOpenedStaysOpenedAndIsNoMoveOfTheStory() =
        play {
            begin()
            openFeed()
            val playback = now.playback
            repeat(2) { tell(Intent.Watch(playback, "sleeve")) }
            tell(Intent.Watch(playback - 1, "home"))
            assertEquals(
                setOf("sleeve"),
                now.viewState.player.watched
                    .toSet(),
            )
            assertTrue(
                time.director.journal.inputs
                    .isEmpty(),
            )
            assertNotNull(now.view.pack)
        }

    @Test
    fun oneTouchTakesALineAndTheNextGivesItBackWhileTheStoryStandsStill() =
        play {
            begin()
            openFeed()

            fun post() = Social.feed(now, square).entries.first() as Social.PostView
            for (kept in listOf(true, false)) {
                tell(Intent.Play(assertNotNull(Social.keep(now, post().line))))
                assertEquals(kept, post().line.kept)
                assertEquals(3, now.view.revealed)
            }
            val old = Social.feed(now, square).entries.last() as Social.PostView
            assertNull(Social.keep(now, old.line), "what lay there before the story is not taken")
        }
}
