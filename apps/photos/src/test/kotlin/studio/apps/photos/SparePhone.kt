package studio.apps.photos

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.LocalSaveableStateRegistry
import androidx.compose.runtime.saveable.SaveableStateRegistry
import androidx.compose.runtime.setValue
import androidx.compose.ui.node.RootForTest
import kotlinx.coroutines.CoroutineDispatcher
import studio.engine.director.Pace
import studio.engine.session.Intent
import studio.engine.session.TitleSession
import studio.engine.vm.Input
import studio.kernel.AppId
import studio.kernel.AssetId
import studio.kernel.ContactId
import studio.kernel.EngineApi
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
import studio.ui.phone.plugin.AppPlugin
import studio.ui.phone.plugin.AppRoute
import studio.ui.phone.plugin.SessionPhoneHost
import studio.ui.phone.plugin.SurfaceRequest
import studio.ui.phone.shell.PhoneNavigator
import studio.ui.phone.shell.Steady
import studio.ui.testkit.ViewFrames
import kotlin.coroutines.ContinuationInterceptor

private const val NOON = 720
private const val PURSE = 5
private const val PICTURES = 60
private const val MOMENT = 100L
private const val PAGE = 1_000L
private const val FRAME = 32L

/** An evening on which somebody else's phone comes into his hand twice, each time for five minutes. The gallery is open on it. */
@Suppress("MagicNumber") // Minutes of one evening.
internal class SparePhone {
    private val frames = ViewFrames()
    private val burst = mapOf("bed-a" to "A bed", "bed-b" to "The same bed")
    private val files = alts + burst + List(PICTURES) { "p$it" }.associateWith { it }

    private fun at(minute: Int) = StoryInstant(may(DAY), StoryClock(minute))

    private fun handover(
        phone: PhoneId,
        minute: Int,
    ) = Op.Sys(SysEvent(StoryEvents.HANDOVER, mapOf("phone" to phone.value, "holder" to me.value)), at(minute))

    private val manifest = TitleManifest(TitleId("sample"), "Sample", 1, EngineApi.CURRENT, seasons = emptyList())
    private val phones = PhonesTable(listOf(Device(own, me, listOf(chat)), Device(spare, owner, emptyList())))
    val title =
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
        files.keys.mapIndexed { index, id ->
            val yard = "yards".takeIf { id == "yard" || id == "shed" }
            Photo(
                AssetId(id),
                spare,
                yard,
                burst = "bed".takeIf { id in burst },
                made = at(NOON - PICTURES * 2 - index),
            )
        }

    private val episode =
        EpisodePack(
            PackHeader(manifest.id, SeasonId("s1"), 1, "Sample", may(DAY), "").copy(
                assetRefs =
                    files.map { (id, alt) ->
                        AssetRef(id, "image", false, picture = PictureMetadata(alt, emptyList()))
                    },
            ),
            listOf(
                Op.Enter(OpContext.InThread(chat)),
                Op.Say(owner, Body.Text("Yours for a while"), at(NOON)),
                handover(spare, NOON + 1),
                Op.Enter(OpContext.InScene),
                Op.Ask(0),
                handover(own, NOON + 2),
                Op.Enter(OpContext.InThread(chat)),
                Op.Say(owner, Body.Text("Once more"), at(NOON + PURSE)),
                handover(spare, NOON + PURSE + 1),
                Op.Enter(OpContext.InScene),
                Op.Ask(1),
                Op.Lock("End", true),
            ),
            listOf(asked("Done?"), asked("And now?")),
        ).withTables(
            mapOf(PhoneTurns.TABLE.name to PhoneTurns.TABLE.encode(PhoneTurns(own, me))),
            mapOf(
                ExamTable.TABLE.name to ExamTable.TABLE.encode(ExamTable(listOf(Exam(spare, PURSE)))),
                PhotoTable.TABLE.name to
                    PhotoTable.TABLE.encode(PhotoTable(listOf(PhotoTable.Album("yards", "Yards", spare)), photos)),
            ),
        )

    private fun asked(words: String) =
        InteractionDef(Presentation.CARD, null, Resolution.COMMIT, words, null, listOf(OptionDef("Yes")))

    /** What can happen to him while the gallery is open. */
    inner class Life(
        val session: TitleSession,
        private val plugin: () -> AppPlugin,
        val step: (Long) -> Unit,
    ) {
        var process by mutableStateOf(Process(plugin(), SaveableStateRegistry(null) { true }))
            private set

        /** The app goes and comes back. All that is left of it is what was written down. */
        fun ends() {
            process = Process(plugin(), SaveableStateRegistry(process.saved.performSave()) { true })
            step(PAGE)
        }

        /** The question is answered, whatever lies open, and the story takes the phone back. */
        fun theDeskTakesIt() {
            session.intent(Intent.Play(Input.Choose(0, 0)))
            step(PAGE)
        }
    }

    /** The phone comes into his hand again. */
    fun Life.takesItUp() = session.takeItUp { step(PAGE) }

    class Process(
        val plugin: AppPlugin,
        val saved: SaveableStateRegistry,
    )

    fun play(walk: Life.(GalleryHand) -> Unit) =
        VirtualDirector(
            { scope, clock ->
                val dispatcher = scope.coroutineContext[ContinuationInterceptor] as CoroutineDispatcher
                TitleSession(scope, title, episode, clock, dispatcher = dispatcher)
            },
            { it.state },
        ).use { time ->
            val session = time.director
            session.intent(Intent.SetPace(Pace.INSTANT))
            session.takeItUp(time::advanceUntilIdle)
            val worker = checkNotNull(time.scope.coroutineContext[ContinuationInterceptor])
            val app = { photosApp(session, title, GalleryMedia(episode, PaintedPictures, null), worker) }
            val host = SessionPhoneHost(session, title, Nowhere, Unit) {}
            frames.mount { view ->
                val step = { millis: Long ->
                    frames.advance(millis)
                    time.advanceUntilIdle()
                    frames.advance(FRAME)
                    (view.getChildAt(0) as RootForTest).measureAndLayoutForTest()
                }
                val life = Life(session, app, step)
                view.setContent {
                    StudioTheme(reduceMotion = true) {
                        val now = life.process
                        CompositionLocalProvider(
                            LocalStudioLexicon provides Words.of("en"),
                            LocalSaveableStateRegistry provides now.saved,
                        ) {
                            examinedPhone(
                                session,
                                title,
                            ) { key(Steady(now)) { now.plugin.Screen(AppRoute(gallery), host) } }
                        }
                    }
                }
                repeat(2) { step(MOMENT) }
                life.walk(GalleryHand(view, step))
            }
            host.close()
        }

    /** He reads the message on his own phone, and takes up the other one, which lies there locked. */
    private fun TitleSession.takeItUp(settle: () -> Unit) =
        listOf(Intent.Unlock(), Intent.Focus(OpContext.InThread(chat)), Intent.Unlock()).forEach {
            intent(it)
            settle()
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

    companion object {
        val own = PhoneId("own")
        private val spare = PhoneId("spare")
        private val me = ContactId("me")
        private val owner = ContactId("owner")
        private val chat = ThreadId("desk")
        private val gallery = AppId("photos")
        private const val DAY = 9

        /** The pictures that stand first, by what the writer says can be seen on them. */
        val alts = mapOf("gate" to "A gate", "yard" to "A yard", "shed" to "A shed")
    }
}
