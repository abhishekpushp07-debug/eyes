@file:Suppress("MagicNumber") // Hours and places of made-up messages.

package studio.surfaces

import android.os.SystemClock
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.node.RootForTest
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getAllSemanticsNodes
import androidx.compose.ui.semantics.getOrNull
import androidx.core.view.allViews
import androidx.core.view.isVisible
import kotlinx.coroutines.CoroutineDispatcher
import org.junit.Assert.assertTrue
import org.robolectric.shadows.ShadowDialog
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
import studio.script.model.ir.SayMeta
import studio.script.model.pack.TitlePack
import studio.script.model.story.FilmDef
import studio.script.model.story.FilmTable
import studio.surfaces.film.FilmMemory
import studio.surfaces.film.FilmPages
import studio.testkit.VirtualDirector
import studio.ui.phone.glass.Glass
import studio.ui.phone.glass.LocalGlass
import studio.ui.phone.plugin.AppRoute
import studio.ui.phone.plugin.FilmDoor
import studio.ui.phone.plugin.FilmServices
import studio.ui.phone.plugin.PhotoServices
import studio.ui.phone.plugin.SessionPhoneHost
import studio.ui.phone.plugin.SurfaceRequest
import studio.ui.phone.shell.PhoneNavigator
import kotlin.coroutines.ContinuationInterceptor

/** Films in the conversation of the app itself, and the page that opens over it. */
internal abstract class FilmConversation {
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

    /** Whether the phone locks for the night, or only for a while. */
    protected var lockEnds = false

    /** Whether she sends the first film once more. */
    protected var twice = false

    private fun pack(
        film: FilmDef,
        meta: SayMeta,
    ) = EpisodePack(
        PackHeader(manifest.id, SeasonId("s"), 1, "", day, ""),
        listOfNotNull(
            Op.Enter(chat),
            Op.Say(other.id, film(film.id, "The yard, last night."), at(41), meta),
            if (twice) Op.Say(other.id, film(film.id, "Look again."), at(41)) else null,
            Op.Say(other.id, film(AssetId("lost")), at(42)),
            Op.Say(self.id, film(Yard.second.id), at(43)),
            Op.Say(self.id, Body.Text("Did you see it?"), at(44)),
            Op.Lock("", endsEpisode = lockEnds),
            Op.Say(self.id, Body.Text("I am back."), at(45)),
        ),
        emptyList(),
        direction = mapOf("films" to FilmTable.TABLE.encode(FilmTable(listOf(film, Yard.second)))),
    )

    protected val engine = FakeVideoEngine(SystemClock::uptimeMillis, 0)
    protected val pictures = mutableSetOf<String>()
    protected var settle: () -> Unit = {}
    protected lateinit var session: TitleSession
    private lateinit var glass: Glass
    private var phone by mutableStateOf<Phone?>(null)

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

    protected fun conversation(
        font: Float = 1f,
        dark: Boolean = true,
        film: FilmDef = Yard.film,
        meta: SayMeta = SayMeta(),
        play: FilmPhone.() -> Unit,
    ) = VirtualDirector(
        { scope, clock ->
            val queue = scope.coroutineContext[ContinuationInterceptor] as CoroutineDispatcher
            TitleSession(scope, title, pack(film, meta), clock, dispatcher = queue)
        },
        { it.state },
    ).use { time ->
        settle = time::advanceUntilIdle
        session = time.director
        glass = Glass(session)
        for (intent in listOf(Intent.SetPace(Pace.INSTANT), Intent.Unlock(), Intent.Focus(chat))) {
            time.director.intent(intent)
            time.advanceUntilIdle()
        }
        val pack = pack(film, meta)
        phone = Phone(pack)
        filmPhone(font, dark, { phone?.let { Shown(it) } }) {
            turn(10)
            time.advanceUntilIdle()
            turn(30)
            play()
        }
        phone?.close()
        phone = null
    }

    /** Everything that is built when the phone comes into his hand. */
    private inner class Phone(
        private val pack: EpisodePack,
        val hand: PhoneInHand = PhoneInHand(),
    ) : AutoCloseable {
        val pages =
            FilmPages(session, engine, FilmMemory()) { name ->
                pictures += name
                Yard.pictures.of(AssetId(name))
            }
        val host =
            SessionPhoneHost(session, title, Nowhere, ChatServices(session, pack, Services(pages), EpisodeMedia)) {}

        fun next(ended: Boolean) = Phone(pack, hand.next(ended))

        override fun close() = host.close()
    }

    @Composable
    private fun Shown(phone: Phone) =
        phone.hand.Around {
            phone.pages.Kept()
            val screen = remember { ChatPlugins.forTitle(title).first { it.kind == "chat" } }
            CompositionLocalProvider(LocalGlass provides glass) {
                screen.Screen(AppRoute(thread.host, thread.id), phone.host)
            }
        }

    /** The phone goes and another one comes: out of the settings, or, with [ended], in a new process. */
    protected fun FilmPhone.comesAgain(ended: Boolean) {
        val old = checkNotNull(phone)
        val next = old.next(ended)
        phone = null
        turn(2)
        assertTrue(page().isEmpty())
        old.close()
        phone = next
        turn(60)
    }

    /** Which film the phone in his hand has open. */
    protected fun door(): FilmDoor = checkNotNull(phone).pages

    private fun window() =
        ShadowDialog
            .getLatestDialog()
            ?.takeIf { it.isShowing }
            ?.window
            ?.decorView

    /** Whether he sees the page of a film. One that is laid aside is still open. */
    protected fun seen(): Boolean = window()?.isVisible == true

    /** What stands on the page of a film. Empty while none is open. */
    protected fun page(): List<SemanticsNode> {
        val window = window() ?: return emptyList()
        val roots =
            window.allViews
                .filterIsInstance<RootForTest>()
                .toList()
        return roots.onEach { it.measureAndLayoutForTest() }.flatMap { it.semanticsOwner.getAllSemanticsNodes(true) }
    }

    protected fun button(name: String) = page().firstOrNull { it.said == name && SemanticsActions.OnClick in it.config }

    protected fun says(words: String) = page().any { words in it.said || words in it.label }

    /** The picture of the film that the strip points at. While a film runs the strip says no number, and the player knows it. */
    protected fun stands(): Int {
        val strip = page().single { SemanticsActions.SetProgress in it.config }
        val said = strip.config.getOrNull(SemanticsProperties.ProgressBarRangeInfo) ?: return player().frame()
        return said.current.toInt()
    }

    private fun player() = checkNotNull(engine.at(ClipRole.MAIN))

    /** The message whose film is open, seen or not. */
    protected fun opened() = phone?.pages?.open

    protected fun SemanticsNode.press() = assertTrue(checkNotNull(config[SemanticsActions.OnClick].action)())

    protected fun FilmPhone.touched() {
        films().first().press()
        turn(60)
        assertTrue("no page", page().isNotEmpty())
    }

    /** The phone sets it when it draws a call over itself. */
    protected fun called(rings: Boolean) {
        val set = Glass::class.java.methods.single { it.name.startsWith("setCalled") }
        set.invoke(glass, rings)
    }

    protected fun runs() = engine.at(ClipRole.MAIN)?.state?.value

    /** His own film lies ready, and he sends it. */
    protected fun FilmPhone.sends() {
        val send = nodes().single { it.said == "Send" }
        assertTrue(checkNotNull(send.config[SemanticsActions.OnClick].action)())
        repeat(3) {
            settle()
            turn(30)
        }
    }

    /** What is a film and can be touched, from the top. */
    protected fun FilmPhone.films() =
        nodes()
            .filter { "Video 0:10" in it.said && SemanticsActions.OnLongClick in it.config }
            .sortedBy { it.boundsInRoot.top }
}
