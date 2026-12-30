package studio.surfaces

import android.graphics.Bitmap
import android.os.SystemClock
import androidx.compose.foundation.Image
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.semantics.SemanticsActions
import kotlinx.coroutines.CoroutineDispatcher
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.apps.chat.ChatPlugins
import studio.apps.chat.ChatServices
import studio.engine.director.Pace
import studio.engine.session.Intent
import studio.engine.session.TitleSession
import studio.kernel.AppId
import studio.kernel.AssetId
import studio.kernel.ContactId
import studio.kernel.SeasonId
import studio.kernel.StoryClock
import studio.kernel.StoryDate
import studio.kernel.StoryInstant
import studio.kernel.ThreadId
import studio.kernel.TitleId
import studio.media.video.api.ClipRole
import studio.media.video.fake.FakeVideoEngine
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
import studio.script.model.story.FilmTable
import studio.surfaces.film.FilmMemory
import studio.surfaces.film.FilmPages
import studio.testkit.VirtualDirector
import studio.ui.phone.plugin.AppRoute
import studio.ui.phone.plugin.FilmServices
import studio.ui.phone.plugin.PhotoServices
import studio.ui.phone.plugin.SessionPhoneHost
import studio.ui.phone.plugin.SurfaceRequest
import studio.ui.phone.shell.PhoneNavigator
import studio.ui.testkit.Shot
import studio.ui.testkit.ShotConfig
import kotlin.coroutines.ContinuationInterceptor

/** Films in the conversation of the app itself: one was sent to him, one he sent, and one nobody can show. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
@Suppress("MagicNumber") // Hours and places of made-up messages.
internal class FilmRowTest {
    private val self = Contact(ContactId("self"), "You", kind = ContactKind.ME)
    private val other = Contact(ContactId("sender"), "Nia")
    private val thread =
        ThreadDef(ThreadId("nia"), "Nia", ThreadKind.CHAT, "Nia", AppId("chat"), listOf(self.id, other.id))
    private val chat = OpContext.InThread(thread.id)
    private val manifest = TitleManifest(TitleId("sample"), "A", 1, 1, seasons = emptyList())
    private val title =
        TitlePack(
            manifest,
            Cast(listOf(self, other), listOf(thread)),
            emptyMap(),
            CatalogEntry.from(manifest),
            emptyMap(),
            emptyMap(),
            false,
        )
    private val day = StoryDate(2031, 10, 7)
    private val pack =
        EpisodePack(
            PackHeader(manifest.id, SeasonId("s"), 1, "", day, ""),
            listOf(
                Op.Enter(chat),
                Op.Say(other.id, film(Yard.film.id, "The yard, last night."), at(41)),
                Op.Say(other.id, film(AssetId("lost")), at(42)),
                Op.Say(self.id, film(Yard.second.id), at(43)),
                Op.Say(self.id, Body.Text("Did you see it?"), at(44)),
                Op.Lock("", true),
            ),
            emptyList(),
            direction = mapOf("films" to FilmTable.TABLE.encode(FilmTable(listOf(Yard.film, Yard.second)))),
        )
    private val engine = FakeVideoEngine(SystemClock::uptimeMillis, 0)
    private val pictures = mutableSetOf<String>()
    private var settle: () -> Unit = {}

    private fun film(
        name: AssetId,
        caption: String = "",
    ) = Body.Media("video", caption = caption, seconds = 10, assets = listOf(name))

    private fun at(minute: Int) = StoryInstant(day, StoryClock(22 * 60 + minute))

    private class Services(
        override val films: FilmPages,
    ) : PhotoServices by EpisodeMedia,
        FilmServices

    private object Nowhere : PhoneNavigator<AppRoute, SurfaceRequest> {
        override fun open(
            app: AppId,
            route: AppRoute,
        ) = Unit

        override fun push(route: AppRoute) = Unit

        override fun back() = Unit

        override fun home() = Unit

        override fun showSurface(request: SurfaceRequest) = Unit
    }

    private fun conversation(
        font: Float = 1f,
        dark: Boolean = true,
        play: FilmPhone.() -> Unit,
    ) = VirtualDirector(
        { scope, clock ->
            val queue = scope.coroutineContext[ContinuationInterceptor] as CoroutineDispatcher
            TitleSession(scope, title, pack, clock, dispatcher = queue)
        },
        { it.state },
    ).use { time ->
        settle = time::advanceUntilIdle
        for (intent in listOf(Intent.SetPace(Pace.INSTANT), Intent.Unlock(), Intent.Focus(chat))) {
            time.director.intent(intent)
            time.advanceUntilIdle()
        }
        val pages =
            FilmPages(time.director, engine, FilmMemory()) { name ->
                pictures += name
                Yard.pictures.of(AssetId(name))
            }
        val services = ChatServices(time.director, pack, Services(pages), EpisodeMedia)
        SessionPhoneHost(time.director, title, Nowhere, services) {}.use { host ->
            val screen = ChatPlugins.forTitle(title).first { it.kind == "chat" }
            filmPhone(font, dark, { screen.Screen(AppRoute(thread.host, thread.id), host) }) {
                turn(10)
                time.advanceUntilIdle()
                turn(30)
                play()
            }
        }
    }

    /** His own film lies ready, and he sends it. */
    private fun FilmPhone.sends() {
        val send = nodes().single { it.said == "Send" }
        assertTrue(checkNotNull(send.config[SemanticsActions.OnClick].action)())
        repeat(3) {
            settle()
            turn(30)
        }
    }

    /** What is a film and can be touched, from the top. */
    private fun FilmPhone.films() =
        nodes()
            .filter { "Video 0:10" in it.said && SemanticsActions.OnLongClick in it.config }
            .sortedBy { it.boundsInRoot.top }

    @Test
    fun everyFilmSaysItsLengthWhoSentItAndWhen() {
        for (font in listOf(1f, ShotConfig.ACCESSIBLE_FONT)) {
            for (dark in listOf(true, false)) {
                lateinit var seen: Bitmap
                conversation(font, dark) {
                    sends()
                    val rows = films()
                    assertEquals("${nodes().map { it.said }}", 2, rows.size)
                    val (his, own) = rows
                    for (word in listOf("The yard, last night.", "Nia", "22:41")) assertTrue(his.said, word in his.said)
                    for ((row, time) in listOf(his to "22:41", own to "22:43")) {
                        assertTrue(row.said, row.said.startsWith("Video 0:10") && time in row.said)
                        assertTrue("on the picture: ${row.label}", "0:10" in row.label && time in row.label)
                        assertEquals("Play", row.config[SemanticsActions.OnClick].label)
                    }
                    seen = draw()
                }
                Shot.capture("film-in-chat", ShotConfig(360, 640, dark, font)) { Image(seen.asImageBitmap(), null) }
            }
        }
    }

    /** A conversation full of films costs a phone their first pictures and nothing else. */
    @Test
    fun nobodyHasTouchedThemSoOnlyTheirFirstPicturesAreRead() =
        conversation {
            turn(60)
            assertEquals(setOf(Yard.poster.value), pictures)
            assertNull(engine.at(ClipRole.MAIN))
        }

    @Test
    fun oneThatNobodyCanShowIsStillSaid() =
        conversation {
            val lost = nodes().filter { "Video 0:10" in it.said }.map { it.id } - films().map { it.id }.toSet()
            assertEquals("${nodes().map { it.said }}", 1, lost.size)
        }
}
