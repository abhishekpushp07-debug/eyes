package studio.apps.chat

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import studio.apps.chat.info.GroupFilter
import studio.apps.chat.live.ChatPlayback
import studio.apps.chat.live.MountedIdle
import studio.apps.chat.media.AssetFailures
import studio.apps.chat.media.InstalledBodies
import studio.apps.chat.media.SessionLoops
import studio.apps.chat.media.SessionPhotos
import studio.apps.chat.media.SessionVoice
import studio.apps.chat.media.sessionPhotos
import studio.apps.chat.media.sessionVoice
import studio.apps.chat.proof.ProofPresentation
import studio.engine.director.DirectorMode
import studio.engine.query.selectors
import studio.engine.session.TitleSession
import studio.kernel.ThreadId
import studio.script.model.ThreadKind
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.OpContext
import studio.script.model.story.DeviceNames
import studio.ui.phone.plugin.AppPluginHost
import studio.ui.phone.plugin.AudioServices
import studio.ui.phone.plugin.FilmServices
import studio.ui.phone.plugin.PhotoServices
import studio.ui.phone.plugin.PhotoSlot
import studio.ui.phone.plugin.SessionPhoneHost
import studio.ui.phone.plugin.VideoServices
import studio.ui.phone.plugin.VideoSlot
import kotlin.coroutines.CoroutineContext

public class ChatTools(
    internal val autoSend: Boolean = false,
    internal val proof: ProofPresentation? = null,
    internal val background: CoroutineContext? = null,
    internal val pagePreview: (@Composable (template: String, firstLines: String) -> Unit)? = null,
    internal val search: (@Composable (ThreadId?, () -> Unit) -> Unit)? = null,
)

/** One installation per playback. The session writer never crosses the public plugin boundary. */
public class ChatServices(
    private val owner: TitleSession,
    private val pack: EpisodePack,
    photos: PhotoServices,
    private val voices: AudioServices,
    tools: ChatTools,
) : PhotoServices,
    VideoServices,
    AudioServices by voices {
    public constructor(
        owner: TitleSession,
        pack: EpisodePack,
        photos: PhotoServices,
        voices: AudioServices,
        pagePreview: (@Composable (template: String, firstLines: String) -> Unit)? = null,
    ) : this(owner, pack, photos, voices, ChatTools(pagePreview = pagePreview))

    internal val pagePreview = tools.pagePreview
    internal val autoSend = tools.autoSend
    internal val proof = tools.proof
    internal val search = tools.search

    /** Only a title that names devices has a page for them. */
    internal val namesDevices =
        !DeviceNames.TABLE
            .of(pack)
            ?.device
            .isNullOrEmpty()
    internal val groupFilter = tools.background?.let(::GroupFilter)
    public var transcripts: Boolean by mutableStateOf(false)
    public var nudgesEnabled: Boolean by mutableStateOf(true)
    internal val idle = MountedIdle()
    internal val bodies = InstalledBodies
    private val active = ChatPlayback(owner, owner.state.value.playback)
    private val failures = AssetFailures()
    private val pictures =
        SessionImages(photos.images, failures) { asset ->
            active.owns(owner.state.value) && asset.kind == "image" && asset in pack.header.assetRefs
        }
    internal val loops = (photos.images as? ChatLoopAssets)?.let { SessionLoops(it, pictures) }
    override val images: PhotoSlot get() = pictures
    override val video: VideoSlot? = (photos as? VideoServices)?.video
    internal val films = (photos as? FilmServices)?.films
    public val unavailableAssets: Int get() = failures.count

    override fun close() {
        pictures.detach()
        voices.close()
    }

    internal fun playback(host: AppPluginHost): ChatPlayback? =
        active.takeIf {
            host.services === this && host is SessionPhoneHost<*, *, *> && host.attachedTo(owner) &&
                host.title.manifest.id == pack.header.title && active.owns(owner.state.value)
        }

    /** An authored caption can stand alone. Only fold a second copy of a currently held card title. */
    internal fun repeatsTitle(
        key: String,
        label: String,
    ): Boolean {
        if (proof == null || owner.selectors.pinFacts(key) == null) return false
        return pack.pins.any { it.id.value == key && it.title == label }
    }

    internal fun canSearch(
        host: AppPluginHost,
        thread: ThreadId?,
    ): Boolean {
        if (search == null || playback(host) == null) return false
        val frame = owner.state.value
        val screen = frame.director
        if (!active.owns(frame) || screen.locked || screen.gate != null ||
            screen.mode == DirectorMode.PAUSED
        ) {
            return false
        }
        if (thread == null) return true
        val known =
            host.title.cast.threads
                .singleOrNull { it.id == thread } ?: return false
        return known.kind != ThreadKind.ARCHIVE && frame.view.items(OpContext.InThread(thread)).isNotEmpty()
    }

    internal fun media(host: AppPluginHost): ChatMedia? {
        if (playback(host) == null) return null
        // Every ChatServices instance implements both slot contracts. Verify identity before narrowing the type.
        @Suppress("UNCHECKED_CAST")
        val bound = host as SessionPhoneHost<*, *, ChatServices>
        val photos = bound.sessionPhotos(owner, pack) ?: return null
        val voice = bound.sessionVoice(owner, pack, failures) ?: return null
        return ChatMedia(photos, voice, this)
    }
}

@Stable
internal class ChatMedia(
    val photos: SessionPhotos,
    val voice: SessionVoice,
    private val service: ChatServices,
) {
    val bodies get() = service.bodies
    val loops: SessionLoops? get() = service.loops
    val transcripts: Boolean get() = service.transcripts
}

internal fun AppPluginHost.chatPlayback(): ChatPlayback? = (services as? ChatServices)?.playback(this)
