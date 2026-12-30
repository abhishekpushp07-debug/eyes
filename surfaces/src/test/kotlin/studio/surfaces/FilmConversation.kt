@file:Suppress("MagicNumber") // Hours and places of made-up messages.

package studio.surfaces

import android.os.SystemClock
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.LocalSaveableStateRegistry
import androidx.compose.runtime.saveable.SaveableStateRegistry
import androidx.compose.runtime.setValue
import androidx.compose.ui.node.RootForTest
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.getAllSemanticsNodes
import androidx.core.view.allViews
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

    private fun pack(
        film: FilmDef,
        meta: SayMeta,
    ) = EpisodePack(
        PackHeader(manifest.id, SeasonId("s"), 1, "", day, ""),
        listOf(
            Op.Enter(chat),
            Op.Say(other.id, film(film.id, "The yard, last night."), at(41), meta),
            Op.Say(other.id, film(AssetId("lost")), at(42)),
            Op.Say(self.id, film(Yard.second.id), at(43)),
            Op.Say(self.id, Body.Text("Did you see it?"), at(44)),
            Op.Lock("", true),
        ),
        emptyList(),
        direction = mapOf("films" to FilmTable.TABLE.encode(FilmTable(listOf(film, Yard.second)))),
    )

    protected val engine = FakeVideoEngine(SystemClock::uptimeMillis, 0)
    protected val pictures = mutableSetOf<String>()
    protected var settle: () -> Unit = {}
    protected lateinit var session: TitleSession
    private lateinit var glass: Glass
    private lateinit var registry: SaveableStateRegistry
    private var window by mutableStateOf(true)
    private var kept: Map<String, List<Any?>>? = null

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
        val pages =
            FilmPages(time.director, engine, FilmMemory()) { name ->
                pictures += name
                Yard.pictures.of(AssetId(name))
            }
        val services = ChatServices(time.director, pack(film, meta), Services(pages), EpisodeMedia)
        SessionPhoneHost(time.director, title, Nowhere, services) {}.use { host ->
            val screen = ChatPlugins.forTitle(title).first { it.kind == "chat" }
            filmPhone(font, dark, { Phone { screen.Screen(AppRoute(thread.host, thread.id), host) } }) {
                turn(10)
                time.advanceUntilIdle()
                turn(30)
                play()
            }
        }
    }

    /** The phone around it. Without its window nothing is there, and the next one is built from what was [kept]. */
    @Composable
    private fun Phone(content: @Composable () -> Unit) {
        if (!window) return
        registry = remember { SaveableStateRegistry(kept) { true } }
        CompositionLocalProvider(
            LocalSaveableStateRegistry provides registry,
            LocalGlass provides glass,
            content = content,
        )
    }

    /** Android takes the window away and makes a new one. */
    protected fun FilmPhone.turned() {
        kept = registry.performSave()
        window = false
        turn(2)
        assertTrue(page().isEmpty())
        window = true
        turn(60)
    }

    /** What stands on the page of a film. Empty while none is open. */
    protected fun page(): List<SemanticsNode> {
        val window = ShadowDialog.getLatestDialog()?.takeIf { it.isShowing }?.window ?: return emptyList()
        val roots =
            window.decorView.allViews
                .filterIsInstance<RootForTest>()
                .toList()
        return roots.onEach { it.measureAndLayoutForTest() }.flatMap { it.semanticsOwner.getAllSemanticsNodes(true) }
    }

    protected fun button(name: String) = page().firstOrNull { it.said == name && SemanticsActions.OnClick in it.config }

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
