package studio.apps.chat

import androidx.compose.runtime.Composable
import kotlinx.coroutines.CoroutineDispatcher
import studio.engine.session.TitleSession
import studio.kernel.AppId
import studio.kernel.StoryInstant
import studio.kernel.ThreadId
import studio.script.model.ContactKind
import studio.script.model.ir.Body
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Op
import studio.script.model.pack.TitlePack
import studio.testkit.VirtualDirector
import studio.ui.phone.plugin.AppRoute
import studio.ui.phone.plugin.PhotoServices
import studio.ui.phone.plugin.PhotoSlot
import studio.ui.phone.plugin.SessionPhoneHost
import studio.ui.phone.plugin.SurfaceRequest
import studio.ui.phone.shell.PhoneNavigator
import kotlin.coroutines.ContinuationInterceptor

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

internal fun MediaSessionFixture.withOutgoingMessage(
    demo: TitlePack,
    instant: StoryInstant,
    block: (MediaSession, EpisodePack) -> Unit,
) {
    val me =
        cast.contacts
            .single { it.kind == ContactKind.ME }
            .id
    val mine = Op.Say(me, Body.Text("On my way to you"), instant)
    val outgoing = EpisodePack(pack.header, listOf(Op.Enter(context), mine, Op.Lock("End", true)))
    VirtualDirector(
        { scope, clock ->
            val dispatcher = scope.coroutineContext[ContinuationInterceptor] as CoroutineDispatcher
            TitleSession(scope, demo, outgoing, clock, dispatcher = dispatcher)
        },
        { it.state },
    ).use { time: MediaSession -> block(time, outgoing) }
}
