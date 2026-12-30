package studio.apps.photos

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.node.RootForTest
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getAllSemanticsNodes
import androidx.compose.ui.semantics.getOrNull
import kotlinx.coroutines.CoroutineDispatcher
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.engine.director.Pace
import studio.engine.session.Intent
import studio.engine.session.SessionState
import studio.engine.session.TitleSession
import studio.kernel.AppId
import studio.kernel.AssetId
import studio.kernel.ContactId
import studio.kernel.EngineApi
import studio.kernel.SeasonId
import studio.kernel.StoryClock
import studio.kernel.StoryInstant
import studio.kernel.ThreadId
import studio.kernel.TitleId
import studio.script.model.Cast
import studio.script.model.CatalogEntry
import studio.script.model.Contact
import studio.script.model.ContactKind
import studio.script.model.ThreadDef
import studio.script.model.ThreadKind
import studio.script.model.TitleManifest
import studio.script.model.Words
import studio.script.model.ir.AssetRef
import studio.script.model.ir.Body
import studio.script.model.ir.Details
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.OptionDef
import studio.script.model.ir.PackHeader
import studio.script.model.ir.PictureMetadata
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
import studio.script.model.ir.Target
import studio.script.model.pack.TitlePack
import studio.script.model.story.Photo
import studio.script.model.story.PhotoTable
import studio.script.model.words.P58Words
import studio.testkit.VirtualDirector
import studio.ui.kit.LocalStudioLexicon
import studio.ui.kit.StudioTheme
import studio.ui.phone.plugin.AppRoute
import studio.ui.phone.plugin.SessionPhoneHost
import studio.ui.phone.plugin.SurfaceRequest
import studio.ui.phone.shell.PhoneNavigator
import studio.ui.testkit.ViewFrames
import kotlin.coroutines.ContinuationInterceptor
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

/** The story waits until he has read what a photo says about itself. The gallery is one of the roads to it. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK], qualifiers = "w360dp-h640dp-mdpi")
@Suppress("MagicNumber") // Clock steps are written where they are read.
internal class PhotoDetailsTest {
    private val me = ContactId("me")
    private val owner = ContactId("owner")
    private val chat = ThreadId("desk")
    private val app = AppId("photos")
    private val yard = Target.File(AssetId("yard"))
    private val alts = mapOf("gate" to "A gate", "yard" to "A yard")
    private val manifest = TitleManifest(TitleId("sample"), "Sample", 1, EngineApi.CURRENT, seasons = emptyList())
    private val title =
        TitlePack(
            manifest,
            Cast(
                listOf(Contact(me, "You", kind = ContactKind.ME), Contact(owner, "Owner")),
                listOf(ThreadDef(chat, "Desk", ThreadKind.CHAT, "Desk", AppId("chat"), listOf(me, owner))),
            ),
            emptyMap(),
            CatalogEntry.from(manifest),
            emptyMap(),
            emptyMap(),
            false,
        )

    @Test
    fun `the photo the story asks for answers it`() {
        for (wants in listOf(Details(yard), yard)) {
            assertNull(after("A yard", wants).interaction, "Nobody heard that he read it, and it wants $wants")
        }
    }

    @Test
    fun `another photo does not`() {
        for (wants in listOf(Details(yard), yard)) assertNotNull(after("A gate", wants).interaction)
    }

    /** Nobody refuses it aloud either: he has only read a page. */
    @Test
    fun `a story that stands still hears nothing`() {
        val state = after("A yard", Details(yard), held = true)
        assertNotNull(state.interaction)
        assertNull(state.lastRejection)
    }

    private fun pack(wants: Target): EpisodePack {
        val arts = alts.map { (id, alt) -> AssetRef(id, "image", false, picture = PictureMetadata(alt, emptyList())) }
        val at = StoryInstant(may(9), StoryClock(530))
        val ops =
            listOf(
                Op.Enter(OpContext.InThread(chat)),
                Op.Say(owner, Body.Text("Look at it"), at),
                Op.Ask(0),
                Op.Say(me, Body.Text("I have seen it"), at),
                Op.Lock("End", true),
            )
        val option = OptionDef("Read", targets = listOf(wants))
        val asked = InteractionDef(Presentation.ACTION, null, Resolution.COMMIT, "Look", null, listOf(option))
        val header = PackHeader(manifest.id, SeasonId("s1"), 1, "Sample", may(9), "").copy(assetRefs = arts)
        val photos = PhotoTable(emptyList(), alts.keys.map { Photo(AssetId(it), made = at) })
        return EpisodePack(header, ops, listOf(asked))
            .withTables(emptyMap(), mapOf(PhotoTable.TABLE.name to PhotoTable.TABLE.encode(photos)))
    }

    /** The story as it stands when he has opened the details of [photo] in the gallery. */
    private fun after(
        photo: String,
        wants: Target,
        held: Boolean = false,
    ): SessionState {
        val pack = pack(wants)
        return VirtualDirector(
            { scope, clock ->
                val dispatcher = scope.coroutineContext[ContinuationInterceptor] as CoroutineDispatcher
                TitleSession(scope, title, pack, clock, dispatcher = dispatcher)
            },
            { it.state },
        ).use { time ->
            val session = time.director
            time.startsTheStory()
            if (held) session.intent(Intent.Pause)
            val background = checkNotNull(time.scope.coroutineContext[ContinuationInterceptor])
            val plugin = photosApp(session, title, GalleryMedia(pack, PaintedPictures, null), background)
            val host = SessionPhoneHost(session, title, Nowhere, Unit) {}
            val frames = ViewFrames()
            frames.mount { view ->
                view.setContent {
                    StudioTheme(reduceMotion = true) {
                        CompositionLocalProvider(LocalStudioLexicon provides Words.of("en")) {
                            plugin.Screen(AppRoute(app), host)
                        }
                    }
                }
                for (label in listOf(null, photo, Words.of("en").text(P58Words.DETAILS))) {
                    label?.let { view.press(it) }
                    frames.advance(1_000)
                    time.advanceUntilIdle()
                    frames.advance(32)
                    (view.getChildAt(0) as RootForTest).measureAndLayoutForTest()
                }
            }
            host.close()
            session.state.value
        }
    }

    /** He reads the message that asks him, and then he goes to the gallery. */
    private fun VirtualDirector<TitleSession, SessionState>.startsTheStory() {
        val way = listOf(Intent.SetPace(Pace.INSTANT), Intent.Unlock(), Intent.Focus(OpContext.InThread(chat)))
        for (step in way + Intent.Focus(OpContext.InApp(app))) {
            director.intent(step)
            advanceUntilIdle()
        }
        assertNotNull(director.state.value.interaction, "The question is not asked")
    }

    private fun ComposeView.press(label: String) {
        val nodes = (getChildAt(0) as RootForTest).semanticsOwner.getAllSemanticsNodes(mergingEnabled = true)
        val node =
            nodes.single { node ->
                val said = node.config.getOrNull(SemanticsProperties.ContentDescription).orEmpty()
                val text = node.config.getOrNull(SemanticsProperties.Text).orEmpty()
                SemanticsActions.OnClick in node.config && label in said + text.map { it.text }
            }
        assertEquals(true, node.config[SemanticsActions.OnClick].action?.invoke())
    }

    private object Nowhere : PhoneNavigator<AppRoute, SurfaceRequest> {
        override fun open(
            app: AppId,
            route: AppRoute,
        ) = error("Unexpected app switch")

        override fun push(route: AppRoute) = error("Unexpected route")

        override fun back() = error("Unexpected back")

        override fun home() = error("Unexpected home")

        override fun showSurface(request: SurfaceRequest) = error("Unexpected surface")
    }
}
