package studio.apps.social

import kotlinx.coroutines.CoroutineDispatcher
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.engine.director.Pace
import studio.engine.session.Intent
import studio.engine.session.SessionState
import studio.engine.session.TitleSession
import studio.engine.social.Social
import studio.kernel.AppId
import studio.kernel.ContactId
import studio.kernel.SeasonId
import studio.kernel.StoryClock
import studio.kernel.StoryDate
import studio.kernel.StoryInstant
import studio.kernel.ThreadId
import studio.kernel.TitleId
import studio.script.model.AppDef
import studio.script.model.Cast
import studio.script.model.CatalogEntry
import studio.script.model.Contact
import studio.script.model.ContactKind
import studio.script.model.ThreadDef
import studio.script.model.ThreadKind
import studio.script.model.TitleManifest
import studio.script.model.ir.Body
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.PackHeader
import studio.script.model.pack.TitlePack
import studio.script.model.story.SocialTable
import studio.script.model.story.Story
import studio.script.model.story.StoryLine
import studio.testkit.VirtualDirector
import studio.ui.kit.StudioTheme
import studio.ui.phone.plugin.AppRoute
import studio.ui.phone.plugin.SessionPhoneHost
import studio.ui.phone.plugin.SurfaceRequest
import studio.ui.phone.shell.PhoneNavigator
import kotlin.coroutines.ContinuationInterceptor
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** The mounted app in a running story: nothing is touched except where the test says so. */
@Suppress("MagicNumber")
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK], qualifiers = "w360dp-h640dp-mdpi")
internal class SocialPluginTest {
    private val square = AppId("square")
    private val pond = ThreadId("pond")
    private val talk = ThreadId("talk")
    private val ann = Contact(ContactId("ann"), "Ann")
    private val me = Contact(ContactId("me"), "Me", kind = ContactKind.ME)
    private val both = listOf(ann.id, me.id)
    private val apps = listOf(AppDef(square, "social", "Square"), AppDef(AppId("chat"), "chat", "Chat"))
    private val manifest = TitleManifest(TitleId("sample"), "A", 1, 1, seasons = emptyList(), apps = apps)
    private val title =
        TitlePack(
            manifest = manifest,
            cast =
                Cast(
                    listOf(ann, me),
                    listOf(
                        ThreadDef(pond, "Ann", ThreadKind.APP, "Ann", square, both),
                        ThreadDef(talk, "Ann", ThreadKind.CHAT, "Ann", AppId("chat"), both),
                    ),
                ),
            lexicon = emptyMap(),
            catalog = CatalogEntry.from(manifest),
            places = emptyMap(),
            assets = emptyMap(),
            release = false,
        )
    private val pack =
        EpisodePack(
            PackHeader(manifest.id, SeasonId("winter"), 1, "", day, ""),
            listOf(
                Op.Enter(OpContext.InThread(pond)),
                say(ann, FIRST, EIGHT),
                say(me, MINE, NINE),
                say(ann, LATER, TEN),
                Op.Enter(OpContext.InThread(talk)),
                say(ann, WHISPER, TEN),
                Op.Lock("Night", true),
            ),
        )
    private val told = Story("night", StoryLine(pack.header.season, 1, 1), minutes = 600)
    private val withStory =
        pack.withTables(
            mapOf(SocialTable.TABLE.name to SocialTable.TABLE.encode(SocialTable(story = listOf(told)))),
        )

    private fun say(
        from: Contact,
        text: String,
        hour: Int,
    ) = Op.Say(from.id, Body.Text(text), StoryInstant(day, StoryClock(hour * HOUR)))

    private fun played(
        pack: EpisodePack = this.pack,
        check: Phone.() -> Unit,
    ) {
        val time =
            VirtualDirector(
                { scope, clock ->
                    val dispatcher = scope.coroutineContext[ContinuationInterceptor] as CoroutineDispatcher
                    TitleSession(scope, title, pack, clock, dispatcher = dispatcher)
                },
                { it.state },
            )
        time.use {
            val session = it.director
            session.intent(Intent.SetPace(Pace.FAST))
            session.intent(Intent.Unlock())
            it.advanceUntilIdle()
            val host = SessionPhoneHost(session, title, Nowhere, Unit) {}
            val plugin = socialApp(title, session)
            assertEquals(0, plugin.badge(session.state.value))
            onScreen({ StudioTheme { plugin.Screen(AppRoute(square), host) } }) { Phone(it, this).check() }
        }
    }

    private class Phone(
        val time: VirtualDirector<TitleSession, SessionState>,
        val screen: SocialHost,
    ) {
        val frame get() = time.director.state.value

        fun settle() =
            repeat(ROUNDS) {
                time.advanceUntilIdle()
                screen.advance(STEP)
            }

        fun turnTo(context: OpContext?) {
            time.director.intent(Intent.Focus(context))
            settle()
        }

        fun touch(words: String) {
            screen.press(screen.said().first { words in it })
            settle()
        }

        fun sees(words: String) = screen.said().any { words in it }
    }

    @Test
    fun postsComeIntoTheOpenFeedAndOnlyTheOwnOneWaitsForATouch() =
        played {
            turnTo(OpContext.InApp(square))
            assertTrue(sees(FIRST))
            assertTrue(sees(MINE), "the own words stand ready at the foot of the feed")
            assertFalse(sees(LATER))
            assertEquals(1, frame.view.revealed, "the story stands still at the own words")
            screen.press("Post")
            settle()
            assertEquals(3, frame.view.revealed)
            assertTrue(sees(MINE) && sees(LATER))
            assertFalse(sees("Post"), "nothing is left to put up")
            assertFalse(sees("<"), "every word of the app is there")
            assertFalse(sees(WHISPER), "a chat line waits in its chat")
            assertEquals(0, socialApp(title, time.director).badge(frame))
        }

    @Test
    fun aStoryIsOpenedAndKeptWithOneTouchAndGivenBackWithTheNext() =
        played(withStory) {
            turnTo(OpContext.InApp(square))
            touch("Story by Ann")
            assertEquals(
                setOf("night"),
                frame.viewState.player.watched
                    .toSet(),
            )
            assertTrue(sees(FIRST) && sees("Keep"))
            touch("Keep")
            assertEquals(
                FIRST,
                Social
                    .feed(frame, square)
                    .kept
                    .single()
                    .words(),
            )
            touch("Let go")
            assertTrue(Social.feed(frame, square).kept.isEmpty())
            touch("Back")
            assertTrue(sees("Square") && sees("seen"))
            assertEquals(1, frame.view.revealed, "to look and to keep is no step of the story")
        }

    private fun Social.Thing.words() = (line.body as? Body.Text)?.text

    @Test
    fun awayFromTheFeedNothingIsTakenAndTheBadgeCountsOnlyWhatWasRevealed() =
        played {
            turnTo(null)
            assertFalse(sees(FIRST))
            assertEquals(0, socialApp(title, time.director).badge(frame))
        }

    @Test
    fun anAppOfAnotherTitleOrKindStaysDark() =
        played {
            val host = SessionPhoneHost(time.director, title, Nowhere, Unit) {}
            onScreen({ StudioTheme { socialApp(title, time.director).Screen(AppRoute(AppId("chat")), host) } }) {
                advance(STEP)
                assertTrue(said().isEmpty())
            }
            onScreen({ StudioTheme { socialApp(null).Screen(AppRoute(square), host) } }) {
                advance(STEP)
                assertTrue(said().isEmpty())
            }
        }

    private object Nowhere : PhoneNavigator<AppRoute, SurfaceRequest> {
        override fun open(
            app: AppId,
            route: AppRoute,
        ) = error("Unexpected app")

        override fun push(route: AppRoute) = error("Unexpected page")

        override fun back() = error("Unexpected back")

        override fun home() = error("Unexpected home")

        override fun showSurface(request: SurfaceRequest) = error("Unexpected surface")
    }

    private companion object {
        const val FIRST = "Home by nine"
        const val MINE = "Sleep well"
        const val LATER = "Lights out"
        const val WHISPER = "Did you see it?"
        const val EIGHT = 20
        const val NINE = 21
        const val TEN = 22
        const val HOUR = 60
        const val ROUNDS = 12
        const val STEP = 64L
        val day = StoryDate(2030, 3, 1)
    }
}
