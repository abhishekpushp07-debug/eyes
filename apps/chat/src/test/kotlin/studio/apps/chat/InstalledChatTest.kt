package studio.apps.chat

import android.graphics.Rect
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.launch
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.apps.chat.composer.LocalQuote
import studio.apps.chat.composer.liveConversation
import studio.apps.chat.live.ChatCues
import studio.apps.chat.media.PhotoPage
import studio.apps.chat.media.liveAttachment
import studio.apps.chat.media.savePhoto
import studio.apps.chat.timeline.PillRegistry
import studio.apps.chat.timeline.eventRow
import studio.engine.director.Pace
import studio.engine.query.mediaPreview
import studio.engine.session.Intent
import studio.engine.session.TitleSession
import studio.engine.vm.Input
import studio.engine.world.Item
import studio.kernel.AppId
import studio.kernel.EngineApi
import studio.kernel.StoryInstant
import studio.kernel.ThreadId
import studio.script.model.ContactKind
import studio.script.model.PacingProfile
import studio.script.model.TitleManifest
import studio.script.model.ir.Body
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Op
import studio.script.model.ir.SysEvent
import studio.script.model.pack.TitlePack
import studio.testkit.VirtualDirector
import studio.ui.kit.Studio
import studio.ui.kit.StudioTheme
import studio.ui.phone.plugin.AppRoute
import studio.ui.phone.plugin.PhotoServices
import studio.ui.phone.plugin.PhotoSlot
import studio.ui.phone.plugin.SessionPhoneHost
import studio.ui.phone.plugin.SurfaceRequest
import studio.ui.phone.shell.PhoneNavigator
import kotlin.coroutines.ContinuationInterceptor
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

internal class InstalledChat(
    session: TitleSession,
    title: TitlePack,
    pack: EpisodePack,
    override val images: PhotoSlot = SessionPhotosTest.RecordingImages(),
    tools: ChatTools = ChatTools(),
) : PhotoServices,
    PhoneNavigator<AppRoute, SurfaceRequest> {
    constructor(
        session: TitleSession,
        title: TitlePack,
        pack: EpisodePack,
        search: @Composable (ThreadId?, () -> Unit) -> Unit,
    ) : this(session, title, pack, tools = ChatTools(search = search))

    val voices = SessionVoiceTest.RecordingVoice()
    val cues = mutableListOf<String>()
    val services =
        ChatServices(session, pack, this, voices, tools = tools).apply {
            transcripts = true
        }
    val host = SessionPhoneHost(session, title, this, services) { cues.add(it) }

    override fun open(
        app: AppId,
        route: AppRoute,
    ) = error("Unexpected navigation")

    override fun push(route: AppRoute) = error("Unexpected push")

    override fun back() = error("Unexpected back")

    override fun home() = error("Unexpected home")

    override fun showSurface(request: SurfaceRequest) = error("Unexpected surface")
}

@Suppress("MagicNumber") // Press burst, reserved row width and number of reveals in the short fixture.
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
class InstalledChatTest {
    private val episode = MediaSessionFixture(voice = true)

    @Test
    fun sameFrameBurstIssuesOneCueAndOneSendAgainstTheMountedVersion() {
        episode.playing().use { time ->
            episode.unlock(time)
            val graph = InstalledChat(time.director, episode.title, episode.pack)
            val first =
                time.director.state.value.view
                    .items(episode.context)
                    .single() as Item.Bubble
            withConversation(content = {
                StudioTheme {
                    liveConversation(graph.host, episode.thread) {
                        liveAttachment(graph.host, episode.thread, first, 288)
                    }
                }
            }) { view ->
                assertTrue("Spoken words" in view.mediaLabels())
                val send = view.sendAction()
                repeat(10) { assertTrue(send()) }
                checkNext(time, graph)
                view.layoutChat()
                assertEquals(
                    3,
                    time.director.state.value.view
                        .items(episode.context)
                        .size,
                )
                assertFalse(send())
                checkNext(time, graph)
                val current = view.sendAction()
                graph.host.close()
                view.layoutChat()
                assertFalse(current())
                checkNext(time, graph)
                assertFalse("Spoken words" in view.mediaLabels())
            }
        }
    }

    @Test
    fun unmountDuringTheOptimisticFlightRetiresTheOldButtonBeforeAcknowledgement() {
        episode.playing().use { time ->
            episode.unlock(time)
            time.director.intent(Intent.SetPace(Pace.NORMAL))
            time.advance(0L)
            val graph = InstalledChat(time.director, episode.title, episode.pack)
            val attached = mutableStateOf(true)
            withConversation(content = {
                StudioTheme {
                    if (attached.value) liveConversation(graph.host, episode.thread) {}
                }
            }) { view ->
                val old = view.sendAction()
                assertTrue(old())
                view.settleChat(1)
                assertEquals(listOf("ui.send"), graph.cues)
                attached.value = false
                view.layoutChat()
                assertFalse(old())
                checkNext(time, graph)
                attached.value = true
                view.layoutChat()
                assertFalse(old())
                assertTrue(view.mediaLabels().any { it.contains("Next") })
                checkNext(time, graph)
            }
        }
    }

    @Test
    fun theBubbleThatFliesIsTheOneThatLands() {
        val fixture = MediaSessionFixture()
        val me =
            fixture.cast.contacts
                .single { it.kind == ContactKind.ME }
                .id
        val mine = Op.Say(me, Body.Text("On my way to you"), StoryInstant(50))
        val pack = EpisodePack(fixture.pack.header, listOf(Op.Enter(fixture.context), mine, Op.Lock("End", true)))
        val chat = fixture.cast.threads.single()
        val pace = PacingProfile(bubbleGapMs = 0)
        val id = fixture.pack.header.title
        val manifest = TitleManifest(id, "Demo", 1, EngineApi.CURRENT, seasons = emptyList(), pacing = pace)
        val title = fixture.title.copy(manifest = manifest)
        VirtualDirector(
            { scope, clock ->
                val dispatcher = scope.coroutineContext[ContinuationInterceptor] as CoroutineDispatcher
                TitleSession(scope, title, pack, clock, dispatcher = dispatcher)
            },
            { it.state },
        ).use { time: MediaSession ->
            time.director.intent(Intent.Unlock())
            time.director.intent(Intent.Focus(fixture.context))
            time.advance(10_000)
            val graph = InstalledChat(time.director, title, pack)
            val plugin = ChatPlugins.forTitle(title).single { it.kind == "chat" }
            var ink = 0
            withConversation(content = {
                StudioTheme(reduceMotion = false) {
                    ink = Studio.colors.bubbleOut.toArgb()
                    plugin.Screen(AppRoute(chat.host, chat.id), graph.host)
                }
            }) { view ->
                assertTrue(view.sendAction()())
                time.advance(0L)
                view.settleChat(6)
                val flying = view.extent(ink)
                view.settleChat(60)
                val landed = view.extent(ink)
                assertTrue(landed.width() > 0 && flying.top > landed.top, "$flying to $landed")
                // Between two pixels an edge may lose one of them.
                assertEquals(landed.width().toFloat(), flying.width().toFloat(), 1f)
                assertEquals(landed.height().toFloat(), flying.height().toFloat(), 1f)
            }
        }
    }

    /** Everything in the colour of an own bubble. */
    private fun ComposeView.extent(ink: Int): Rect {
        val shot = captureChat()
        val all = Rect(shot.width, shot.height, 0, 0)
        for (y in 0 until shot.height) for (x in 0 until shot.width) if (shot.getPixel(x, y) == ink) all.union(x, y)
        return all
    }

    @Test
    fun boundsChangeRetiresTheOldTokenAndRedrawsSendWithoutANewPublication() {
        episode.playing().use { time ->
            episode.unlock(time)
            val graph = InstalledChat(time.director, episode.title, episode.pack)
            val inset = mutableStateOf(0.dp)
            withConversation(content = {
                StudioTheme {
                    liveConversation(graph.host, episode.thread, Modifier.padding(top = inset.value)) {}
                }
            }) { view ->
                val before = time.director.state.value
                val old = view.sendAction()
                inset.value = 24.dp
                view.layoutChat()
                assertTrue(before === time.director.state.value)
                assertFalse(old())
                assertTrue(graph.cues.isEmpty())
                assertTrue(view.sendAction()())
                checkNext(time, graph)
            }
        }
    }

    @Test
    fun previewUsesTheCurrentMediaAndNeverSends() {
        val photo = MediaSessionFixture()
        photo.playing().use { time ->
            photo.unlock(time)
            val graph = InstalledChat(time.director, photo.title, photo.pack)
            val frame = time.director.state.value
            val item = frame.view.items(photo.context).single() as Item.Bubble
            withConversation(content = {
                StudioTheme(reduceMotion = true) {
                    liveConversation(graph.host, photo.thread) {
                        val select = LocalQuote.current
                        BasicText("Quote", Modifier.clickable { select(item) })
                    }
                }
            }) { view ->
                SemanticDriver(view).tap("Quote")
                view.layoutChat()
                assertTrue(view.chatTexts().any { "Blue sky" in it })
                time.advanceUntilIdle()
                assertEquals(frame.committedInputs, time.director.state.value.committedInputs)
                assertTrue(graph.cues.isEmpty())
            }
            graph.host.close()
        }
    }

    @Test
    fun viewerSavesOnlyTheShownPageAndConfirmsOnlyOnePin() {
        val photo = MediaSessionFixture()
        photo.playing().use { time ->
            photo.unlock(time)
            val graph = InstalledChat(time.director, photo.title, photo.pack)
            val photos = checkNotNull(graph.services.media(graph.host)).photos
            val frame = time.director.state.value
            val item = frame.view.items(photo.context).single()
            val cues = ChatCues(photo.title.manifest.phone, emptyMap(), { _, id -> graph.host.cue(id) }) { _, _ -> }

            fun save(page: Int) {
                val target = PhotoPage(photo.thread, item, page)
                val task = time.scope.launch { graph.host.savePhoto(photos, target, cues) }
                time.advanceUntilIdle()
                assertTrue(task.isCompleted)
            }
            save(1)
            assertTrue(graph.cues.isEmpty())
            save(0)
            save(0)
            graph.host.close()
            save(0)
            assertEquals(listOf("ui.pin"), graph.cues)
            assertNull(time.director.state.value.lastRejection)
        }
    }

    @Test
    fun mediaEventsWithOnlyADescriptionUseTheirRevealedPreview() {
        checkEvent("photo", "Evening sky")
    }

    @Test
    fun systemDocumentsExposeTheirOwnNameAndFileCard() {
        checkEvent("document", "notes.txt")
    }

    private fun checkEvent(
        kind: String,
        description: String,
    ) {
        val event = SysEvent("msg.media", mapOf("kind" to kind, "desc" to description))
        val photo = MediaSessionFixture(systemMedia = event)
        photo.playing().use { time ->
            photo.unlock(time)
            val graph = InstalledChat(time.director, photo.title, photo.pack)
            graph.host.intent(Intent.Play(Input.Send))
            time.advanceUntilIdle()
            val frame = time.director.state.value
            val row = frame.view.items(photo.context).last() as Item.Pill
            val label = checkNotNull(frame.view.mediaPreview(photo.thread, row, graph.host.lex)).text
            assertTrue(description in label)
            val registry = PillRegistry.standard(graph.host.lex)
            withConversation(content = {
                StudioTheme { eventRow(row, graph.host, registry, photo.thread) }
            }) { view ->
                if (kind == "document") {
                    assertTrue(description in view.chatTexts())
                    assertTrue(view.chatNodes().any { SemanticsActions.OnClick in it.config })
                } else {
                    assertTrue(label in view.chatTexts())
                }
            }
            graph.host.close()
        }
    }

    private fun checkNext(
        time: MediaSession,
        graph: InstalledChat,
    ) {
        time.advanceUntilIdle()
        val state = time.director.state.value
        assertNull(state.lastRejection)
        assertEquals(listOf("ui.send"), graph.cues)
        assertEquals("Next", state.director.ready?.text)
    }

    private fun ComposeView.sendAction(): () -> Boolean {
        val node = chatNodes().single { it.chatLabel() == "Send" }
        return assertNotNull(node.config[SemanticsActions.OnClick].action)
    }
}
