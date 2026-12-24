package studio.apps.chat

import studio.apps.chat.live.ChatPlayback
import studio.apps.chat.media.AssetFailures
import studio.apps.chat.media.SessionPhotos
import studio.apps.chat.media.SessionVoice
import studio.apps.chat.media.sessionPhotos
import studio.apps.chat.media.sessionVoice
import studio.engine.session.TitleSession
import studio.script.model.ir.EpisodePack
import studio.ui.phone.plugin.AppPluginHost
import studio.ui.phone.plugin.AudioServices
import studio.ui.phone.plugin.PhotoServices
import studio.ui.phone.plugin.SessionPhoneHost

/** One installation per playback. The session writer never crosses the public plugin boundary. */
public class ChatServices(
    private val owner: TitleSession,
    private val pack: EpisodePack,
    photos: PhotoServices,
    voices: AudioServices,
    internal val autoSend: Boolean = false,
    internal val transcripts: Boolean = false,
) : PhotoServices by photos,
    AudioServices by voices {
    private val active = ChatPlayback(owner, owner.state.value.playback)
    private val failures = AssetFailures()
    public val unavailableAssets: Int get() = failures.count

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
        return ChatMedia(photos, voice, transcripts)
    }
}

internal class ChatMedia(
    val photos: SessionPhotos,
    val voice: SessionVoice,
    val transcripts: Boolean,
)

internal fun AppPluginHost.chatPlayback(): ChatPlayback? = (services as? ChatServices)?.playback(this)
