package studio.app

import androidx.lifecycle.Lifecycle
import androidx.lifecycle.coroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import studio.engine.director.DirectorMode
import studio.engine.query.mediaOrigin
import studio.engine.session.PackSource
import studio.engine.session.SessionState
import studio.engine.session.SessionStatus
import studio.engine.session.TitleSession
import studio.engine.world.EpisodeKey
import studio.kernel.AssetId
import studio.kernel.ContentHash
import studio.kernel.Outcome
import studio.kernel.Problem
import studio.kernel.ProblemCode
import studio.kernel.Severity
import studio.kernel.TitleId
import studio.media.audio.ClipPhase
import studio.media.audio.ClipPlayback
import studio.media.audio.PackAudio
import studio.media.audio.TitleSound
import studio.platform.AssetPackSource
import studio.script.model.ir.AssetRef
import studio.script.model.ir.Body
import studio.script.model.ir.EpisodePack
import studio.script.model.pack.TitlePack
import studio.ui.phone.plugin.AudioServices
import studio.ui.phone.plugin.AudioSlot
import studio.ui.phone.plugin.PhotoServices
import studio.ui.phone.plugin.VoicePlayback
import studio.ui.phone.plugin.VoiceTarget
import java.io.InputStream

/** Voice streams must validate the selected edition, including after an installation update. */
internal fun PackSource.openVerifiedMedia(
    title: TitleId,
    asset: AssetId,
    expected: ContentHash,
): Outcome<InputStream> =
    (this as? AssetPackSource)?.openAsset(title, asset, expected)
        ?: Outcome.Err(listOf(Problem(ProblemCode.ASSET_MISSING, Severity.ERROR, "Verified media unavailable")))

/** One owner per playback. Images still belong to the application. */
internal class AppAudio(
    private val lifecycle: Lifecycle,
    private val packs: PackSource,
    private val images: AppImages,
    private val mixer: TitleSound,
) {
    fun forSession(
        session: TitleSession,
        title: TitlePack,
        pack: EpisodePack,
    ): SessionMedia {
        val catalog = VoiceCatalog(title, pack)
        val player = PackAudio(mixer, lifecycle, title.manifest.id, catalog.clips, packs::openVerifiedMedia)
        return SessionMedia(images.forTitle(title), session, lifecycle, catalog, player)
    }
}

internal class VoiceCatalog(
    title: TitlePack,
    pack: EpisodePack,
) {
    private val episode = with(pack.header) { EpisodeKey(this.title, season, this.episode) }
    private val content = pack.header.contentHash
    private val assets =
        pack.header.assetRefs
            .filter { it.kind == "voice" }
            .groupBy { it.op }
    val clips: Map<AssetId, ContentHash> =
        buildMap {
            if (title.manifest.id != episode.title || content.isBlank()) return@buildMap
            for (refs in assets.values) {
                val ref = refs.singleOrNull() ?: continue
                val hash = ref.digestIn(title) ?: continue
                val id = AssetId.of(ref.id).getOrNull() ?: continue
                put(id, hash)
            }
        }

    fun resolve(
        session: TitleSession,
        target: VoiceTarget,
    ): AssetId? {
        val origin = session.mediaOrigin(target.thread, target.item) ?: return null
        if (origin.episode != episode || origin.contentHash != content) return null
        if ((target.item.body as? Body.Media)?.kind != "voice") return null
        if (assets[origin.operation]?.singleOrNull() !== target.asset) return null
        val id = AssetId.of(target.asset.id).getOrNull() ?: return null
        return id.takeIf { clips[it]?.hex == target.asset.hash && it in clips }
    }

    private fun AssetRef.digestIn(title: TitlePack): ContentHash? {
        val digest = hash ?: return null
        if (placeholder || op == null || title.assets[id] != digest) return null
        return try {
            ContentHash(digest)
        } catch (_: IllegalArgumentException) {
            null
        }
    }
}

internal class SessionMedia(
    photos: PhotoServices,
    private val session: TitleSession,
    lifecycle: Lifecycle,
    private val catalog: VoiceCatalog,
    private val player: PackAudio,
) : PhotoServices by photos,
    AudioServices,
    AudioSlot {
    override val audio: AudioSlot get() = this
    private val playback = session.state.value.playback

    private class Selection(
        val id: AssetId,
        val target: VoiceTarget,
        val startMs: Long? = null,
    ) {
        fun matches(other: VoiceTarget): Boolean =
            target.item === other.item && target.asset === other.asset && target.thread == other.thread
    }

    private val selected = MutableStateFlow<Selection?>(null)
    private var closed = false
    private val monitor =
        lifecycle.coroutineScope.launch(start = CoroutineStart.LAZY) {
            session.state.first {
                if (it.audioBlocked()) player.pause()
                it.status != SessionStatus.PLAYING || it.playback != playback
            }
            close()
        }

    init {
        monitor.start()
    }

    private fun SessionState.audioBlocked(): Boolean =
        director.locked || director.gate != null || director.mode == DirectorMode.PAUSED

    private fun resolve(target: VoiceTarget): AssetId? {
        val state = session.state.value
        if (closed || state.playback != playback || state.audioBlocked()) return null
        return catalog.resolve(session, target)
    }

    override fun updates(target: VoiceTarget): Flow<VoicePlayback> {
        val id = resolve(target) ?: return flowOf(VoicePlayback(unavailable = true))
        return player.playback
            .combine(selected) { status, active ->
                if (active?.matches(target) == true) status.describe(id) else VoicePlayback()
            }.distinctUntilChanged()
    }

    private fun ClipPlayback.describe(id: AssetId): VoicePlayback =
        if (clip != id) {
            VoicePlayback()
        } else {
            VoicePlayback(
                selected = true,
                playing = phase == ClipPhase.PLAYING || phase == ClipPhase.LOADING,
                unavailable = phase == ClipPhase.ERROR,
                rate = rate,
            )
        }

    // The prefix is append-only during a playback. Draws need no repeated item search or slug parsing.
    override fun positionMs(target: VoiceTarget): Long {
        val active = selected.value ?: return START
        val state = session.state.value
        if (!active.matches(target) || state.playback != playback || state.status != SessionStatus.PLAYING) return START
        if (state.audioBlocked()) return START
        return active.startMs ?: player.positionMs(active.id)
    }

    override fun toggle(
        target: VoiceTarget,
        rate: Float,
    ) {
        val id = resolve(target) ?: return
        val current = selected.value
        val restart = current?.id == id && !current.matches(target)
        val start = current?.takeIf { it.matches(target) }?.startMs
        if (current?.matches(target) != true || start != null) selected.value = Selection(id, target)
        player.toggle(id, rate, restart)
        if (start != null) player.seek(id, start)
    }

    override fun speed(
        target: VoiceTarget,
        rate: Float,
    ) {
        if (selected.value?.matches(target) == true) resolve(target)?.let { player.speed(it, rate) }
    }

    /** A finger on the wave of a note that does not play yet chooses where it will begin. */
    override fun seek(
        target: VoiceTarget,
        positionMs: Long,
    ) {
        val id = resolve(target) ?: return
        val current = selected.value
        if (current?.matches(target) == true && current.startMs == null) return player.seek(id, positionMs)
        player.pause()
        selected.value = Selection(id, target, positionMs)
    }

    override fun close() {
        if (closed) return
        closed = true
        monitor.cancel()
        selected.value = null
        player.close()
    }

    private companion object {
        const val START = 0L
    }
}
