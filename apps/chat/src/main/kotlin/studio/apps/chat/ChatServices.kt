package studio.apps.chat

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import studio.apps.chat.live.ChatPlayback
import studio.apps.chat.live.MountedIdle
import studio.apps.chat.media.AssetFailures
import studio.apps.chat.media.InstalledBodies
import studio.apps.chat.media.SessionLoops
import studio.apps.chat.media.SessionPhotos
import studio.apps.chat.media.SessionVoice
import studio.apps.chat.media.sessionPhotos
import studio.apps.chat.media.sessionVoice
import studio.engine.session.TitleSession
import studio.script.model.ir.EpisodePack
import studio.ui.phone.plugin.AppPluginHost
import studio.ui.phone.plugin.AudioServices
import studio.ui.phone.plugin.PhotoServices
import studio.ui.phone.plugin.PhotoSlot
import studio.ui.phone.plugin.SessionPhoneHost

/** One installation per playback. The session writer never crosses the public plugin boundary. */
public class ChatServices(
    private val owner: TitleSession,
    private val pack: EpisodePack,
    photos: PhotoServices,
    private val voices: AudioServices,
    internal val autoSend: Boolean = false,
    internal val pagePreview: (@Composable (template: String, firstLines: String) -> Unit)? = null,
) : PhotoServices,
    AudioServices by voices {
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
