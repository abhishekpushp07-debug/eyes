package studio.apps.photos

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.node.RootForTest
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getAllSemanticsNodes
import androidx.compose.ui.semantics.getOrNull
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Runnable
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.engine.director.Pace
import studio.engine.phone.examination
import studio.engine.session.Intent
import studio.engine.session.TitleSession
import studio.kernel.AppId
import studio.kernel.AssetId
import studio.kernel.ContactId
import studio.kernel.EngineApi
import studio.kernel.EpisodeId
import studio.kernel.PhoneId
import studio.kernel.SeasonId
import studio.kernel.StoryClock
import studio.kernel.StoryInstant
import studio.kernel.ThreadId
import studio.kernel.TitleId
import studio.script.model.Cast
import studio.script.model.CatalogEntry
import studio.script.model.Contact
import studio.script.model.ContactKind
import studio.script.model.EpisodeRef
import studio.script.model.SeasonDef
import studio.script.model.ThreadDef
import studio.script.model.ThreadKind
import studio.script.model.TitleManifest
import studio.script.model.Words
import studio.script.model.ir.AssetRef
import studio.script.model.ir.Body
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.OptionDef
import studio.script.model.ir.PackHeader
import studio.script.model.ir.PictureMetadata
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
import studio.script.model.ir.SysEvent
import studio.script.model.pack.TitlePack
import studio.script.model.story.Device
import studio.script.model.story.Exam
import studio.script.model.story.ExamTable
import studio.script.model.story.PhoneTurns
import studio.script.model.story.PhonesTable
import studio.script.model.story.Photo
import studio.script.model.story.PhotoTable
import studio.script.model.story.StoryEvents
import studio.testkit.VirtualDirector
import studio.ui.kit.LocalStudioLexicon
import studio.ui.kit.StudioTheme
import studio.ui.phone.examine.examinedPhone
import studio.ui.phone.plugin.AppRoute
import studio.ui.phone.plugin.SessionPhoneHost
import studio.ui.phone.plugin.SurfaceRequest
import studio.ui.phone.shell.PhoneNavigator
import studio.ui.testkit.ViewFrames
import studio.ui.testkit.ViewHand
import kotlin.coroutines.ContinuationInterceptor
import kotlin.coroutines.CoroutineContext
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** The whole app on a phone that lies on the table for two minutes. A first look at a picture takes one of them. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK], qualifiers = "w360dp-h640dp-mdpi")
@Suppress("MagicNumber") // Story minutes, places on the glass and clock steps are written where they are read.
internal class PhotosPluginTest {
    private val own = PhoneId("own")
    private val spare = PhoneId("spare")
    private val me = ContactId("me")
    private val owner = ContactId("owner")
    private val chat = ThreadId("desk")
    private val app = AppId("photos")
    private val frames = ViewFrames()
    private var read = 0
    private val alts = mapOf("gate" to "A gate", "yard" to "A yard", "shed" to "A shed")

    private fun at(minute: Int) = StoryInstant(may(9), StoryClock(minute))

    private fun handover(
        phone: PhoneId,
        minute: Int,
    ) = Op.Sys(SysEvent(StoryEvents.HANDOVER, mapOf("phone" to phone.value, "holder" to me.value)), at(minute))

    private val manifest =
        TitleManifest(
            TitleId("sample"),
            "Sample",
            1,
            EngineApi.CURRENT,
            seasons = listOf(SeasonDef(SeasonId("s1"), "Sample", listOf(EpisodeRef(EpisodeId("e1"), 1, "one.story")))),
        )
    private val phones =
        PhonesTable(listOf(Device(own, me, listOf(chat)), Device(spare, owner, emptyList())))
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
            tables = mapOf(PhonesTable.TABLE.name to PhonesTable.TABLE.encode(phones)),
        )
    private val photos =
        alts.keys.mapIndexed { index, id -> Photo(AssetId(id), spare, made = at(300 - index)) }
    private val episode =
        EpisodePack(
            PackHeader(manifest.id, SeasonId("s1"), 1, "Sample", may(9), "").copy(
                assetRefs =
                    alts.map { (id, alt) ->
                        AssetRef(id, "image", false, picture = PictureMetadata(alt, emptyList()))
                    },
            ),
            listOf(
                Op.Enter(OpContext.InThread(chat)),
                Op.Say(owner, Body.Text("Yours for a while"), at(530)),
                handover(spare, 540),
                Op.Enter(OpContext.InScene),
                Op.Ask(0),
                handover(own, 600),
                Op.Say(owner, Body.Text("Thank you"), at(601)),
                Op.Lock("End", true),
            ),
            listOf(InteractionDef(Presentation.CARD, null, Resolution.COMMIT, "Done?", null, listOf(OptionDef("Yes")))),
            direction = mapOf("choice.4" to JsonObject(mapOf("onTimeout" to JsonPrimitive(0)))),
        ).withTables(
            mapOf(PhoneTurns.TABLE.name to PhoneTurns.TABLE.encode(PhoneTurns(own, me))),
            mapOf(
                ExamTable.TABLE.name to ExamTable.TABLE.encode(ExamTable(listOf(Exam(spare, 2)))),
                PhotoTable.TABLE.name to PhotoTable.TABLE.encode(PhotoTable(emptyList(), photos)),
            ),
        )

    @Test
    fun `an opened picture takes its minute, its neighbours none, and the last one stays until it is turned`() =
        play { view, step ->
            fun left() = examination(state.value, title)?.left
            assertEquals(alts.values.toList(), view.said().filter { it in alts.values })
            assertEquals(2, left())
            view.press("A gate")
            step(1_000)
            assertEquals(1, left(), "The page beside it was not looked at")
            view.swipe(step)
            assertEquals(0, left())
            step(60_000)
            assertEquals(listOf("A yard"), view.said().filter { it in alts.values }, "It may be read to its end")
            view.swipe(step)
            step(2_000)
            assertEquals(emptyList(), view.said().filter { it in alts.values }, "The phone is gone, and nothing opened")
            assertNull(left())
        }

    @Test
    fun `a page that a finger only uncovers for a moment takes no minute`() =
        play { view, step ->
            fun open() = view.said().filter { it in alts.values }
            view.press("A gate")
            step(1_000)
            val hand = ViewHand(view)
            hand.down(Offset(300f, 344f))
            hand.moves(Offset(180f, 346f))
            step(100)
            assertEquals(listOf("A gate", "A yard"), open(), "Both lie side by side under the finger")
            hand.moves(Offset(295f, 344f))
            hand.up()
            step(1_200)
            assertEquals(listOf("A gate"), open())
            assertEquals(1, examination(state.value, title)?.left)
        }

    /** A phone can hold thousands of pictures, and the finger waits for none of them. */
    @Test
    fun `the pictures are read beside the screen, and the gallery rings for none of them`() =
        play { _, _ ->
            assertTrue(read > 0)
            assertEquals(
                0,
                photosApp(this, title, GalleryMedia(episode, null, null), Dispatchers.Unconfined).badge(state.value),
            )
        }

    private fun ComposeView.nodes() =
        (getChildAt(0) as RootForTest).semanticsOwner.getAllSemanticsNodes(mergingEnabled = true)

    private fun ComposeView.said() =
        nodes().flatMap { it.config.getOrNull(SemanticsProperties.ContentDescription).orEmpty() }

    private fun ComposeView.press(label: String) {
        val node = nodes().single { label in it.config.getOrNull(SemanticsProperties.ContentDescription).orEmpty() }
        assertEquals(true, node.config[SemanticsActions.OnClick].action?.invoke())
    }

    private fun ComposeView.swipe(step: (Long) -> Unit) {
        val hand = ViewHand(this)
        hand.down(Offset(300f, 344f))
        hand.moves(Offset(60f, 350f))
        hand.up()
        step(1_200)
    }

    private fun play(walk: TitleSession.(ComposeView, (Long) -> Unit) -> Unit) =
        VirtualDirector(
            { scope, clock ->
                val dispatcher = scope.coroutineContext[ContinuationInterceptor] as CoroutineDispatcher
                TitleSession(scope, title, episode, clock, dispatcher = dispatcher)
            },
            { it.state },
        ).use { time ->
            val session = time.director
            session.intent(Intent.SetPace(Pace.INSTANT))
            // He reads the message on his own phone. Then the other one lies there locked, and he takes it up.
            for (step in listOf(Intent.Unlock(), Intent.Focus(OpContext.InThread(chat)), Intent.Unlock())) {
                session.intent(step)
                time.advanceUntilIdle()
            }
            assertFalse(session.state.value.director.locked)
            val clock = time.scope.coroutineContext[ContinuationInterceptor] as CoroutineDispatcher
            val background =
                object : CoroutineDispatcher() {
                    override fun dispatch(
                        context: CoroutineContext,
                        block: Runnable,
                    ) = clock.dispatch(context, block).also { read++ }
                }
            val plugin = photosApp(session, title, GalleryMedia(episode, PaintedPictures, null), background)
            val host = SessionPhoneHost(session, title, Nowhere, Unit) {}
            frames.mount { view ->
                view.setContent {
                    StudioTheme(reduceMotion = true) {
                        CompositionLocalProvider(LocalStudioLexicon provides Words.of("en")) {
                            examinedPhone(session, title) { plugin.Screen(AppRoute(app), host) }
                        }
                    }
                }
                val step = { millis: Long ->
                    frames.advance(millis)
                    time.advanceUntilIdle()
                    frames.advance(32)
                    (view.getChildAt(0) as RootForTest).measureAndLayoutForTest()
                }
                step(100)
                session.walk(view, step)
            }
            host.close()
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
