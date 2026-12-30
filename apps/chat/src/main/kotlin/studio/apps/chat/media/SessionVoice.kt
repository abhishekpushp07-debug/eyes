package studio.apps.chat.media

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.Stable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.transformWhile
import studio.engine.query.mediaOrigin
import studio.engine.session.TitleSession
import studio.engine.world.EpisodeKey
import studio.engine.world.Item
import studio.kernel.AssetId
import studio.kernel.ThreadId
import studio.script.model.ir.Body
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Op
import studio.ui.phone.plugin.AudioServices
import studio.ui.phone.plugin.AudioSlot
import studio.ui.phone.plugin.SessionPhoneHost
import studio.ui.phone.plugin.VoicePlayback
import studio.ui.phone.plugin.VoiceTarget

/** Voice defaults follow the live app preference without recreating the playback or its player. */
public val LocalVoiceMuted: ProvidableCompositionLocal<Boolean> = compositionLocalOf { false }

/** What a title lays around the wave of a voice note, such as a handle to open it by. Without one a note looks as it always did. */
public typealias VoiceFrame = @Composable (VoiceTarget, AudioSlot, wave: @Composable () -> Unit) -> Unit

public val LocalVoiceFrame: ProvidableCompositionLocal<VoiceFrame?> = compositionLocalOf { null }

internal fun SessionPhoneHost<*, *, AudioServices>.sessionVoice(
    owner: TitleSession,
    pack: EpisodePack,
    failures: AssetFailures = AssetFailures(),
): SessionVoice? {
    if (!attachedTo(owner) || pack.header.title != title.manifest.id) return null
    return SessionVoice(this, owner, pack, failures)
}

/** Only a still-visible voice operation may bind a player or publish transcript semantics. */
@Stable
internal class SessionVoice(
    private val host: SessionPhoneHost<*, *, AudioServices>,
    private val owner: TitleSession,
    private val pack: EpisodePack,
    private val failures: AssetFailures,
) {
    private val episode = with(pack.header) { EpisodeKey(title, season, this.episode) }
    private val refs =
        pack.header.assetRefs
            .filter { it.kind == "voice" }
            .groupBy { it.op }
    private val audio get() = host.services.audio

    @Composable
    fun bubble(
        thread: ThreadId,
        item: Item,
        expandedByDefault: Boolean = false,
        modifier: Modifier = Modifier,
    ) {
        val id = ArtworkKey(episode, thread, item)
        val state = owner.state.collectAsState()
        val visible by remember(this, id) {
            derivedStateOf {
                state.value.allowsMedia() && owner.mediaOrigin(thread, item) != null
            }
        }
        if (!visible || !host.attachedTo(owner)) return
        val target = remember(this, id) { resolve(thread, item) } ?: return
        val body = target.item.body as? Body.Media ?: return
        key(this, id) { bound(target, body, expandedByDefault, modifier) }
    }

    @Composable
    private fun bound(
        target: VoiceTarget,
        body: Body.Media,
        expandedByDefault: Boolean,
        modifier: Modifier,
    ) {
        val transcript = remember { Transcript(body.transcript) }
        val status = playbackStatus(target)
        if (!active(target)) return
        val duration = (body.seconds ?: ZERO).coerceAtLeast(ZERO) * MILLIS
        controls(target, duration, status, modifier) {
            val showText = expandedByDefault || LocalVoiceMuted.current
            val expanded = transcript.initiallyExpanded(showText, false, status.unavailable)
            key(status.unavailable) {
                transcriptView(transcript, expanded) { line ->
                    active(target) && owner.transcriptShown(owner.state.value, target.item, line)
                }
            }
        }
    }

    @Composable
    private fun playbackStatus(target: VoiceTarget): VoicePlayback {
        val source = remember { updates(target) } ?: return VoicePlayback(unavailable = true)
        return source.collectAsState(VoicePlayback()).value
    }

    private fun updates(target: VoiceTarget): Flow<VoicePlayback>? {
        val ref = target.asset
        if (ref.placeholder || ref.hash == null) return null
        val id = AssetId.of(ref.id).getOrNull() ?: return null
        if (failures.known(id) != null) return null
        return audio.updates(target).transformWhile { status ->
            // A brief pause may be followed by resume before recomposition. Keep the player status current.
            if (!owns(target)) return@transformWhile false
            if (status.unavailable) failures.record(id, AssetFault.UNREADABLE)
            val unavailable = failures.known(id) != null
            emit(if (unavailable) VoicePlayback(unavailable = true) else status)
            !unavailable
        }
    }

    fun resolve(
        thread: ThreadId,
        item: Item,
    ): VoiceTarget? {
        if (item !is Item.Bubble) return null
        val origin = owner.mediaOrigin(thread, item) ?: return null
        if (origin.episode != episode || origin.contentHash != pack.header.contentHash) return null
        val op = pack.ops.getOrNull(origin.operation) as? Op.Say ?: return null
        val body = op.body as? Body.Media ?: return null
        if (body !== item.body || body.kind != "voice") return null
        val ref = refs[origin.operation]?.singleOrNull() ?: return null
        return VoiceTarget(thread, item, ref)
    }

    private fun active(target: VoiceTarget): Boolean = owner.state.value.allowsMedia() && owns(target)

    private fun owns(target: VoiceTarget): Boolean =
        host.attachedTo(owner) && owner.mediaOrigin(target.thread, target.item) != null

    @Composable
    private fun controls(
        target: VoiceTarget,
        duration: Long,
        status: VoicePlayback,
        modifier: Modifier,
        transcript: @Composable () -> Unit,
    ) {
        var preferred by remember { mutableStateOf(VoiceRate.NORMAL) }
        val rate = if (status.selected) status.rate.toVoiceRate() else preferred
        val bars = remember { target.asset.voiceBars(duration) }
        val muted = LocalVoiceMuted.current
        val note = VoiceNote(status, rate, bars, muted) { active(target) }
        val head =
            remember(status.unavailable) {
                VoicePlayhead(
                    duration,
                    { if (!status.unavailable && maySample()) audio.positionMs(target) else START },
                    { if (!status.unavailable && active(target)) audio.seek(target, it) },
                )
            }
        val actions =
            VoiceControls(
                toggle = { if (active(target)) audio.toggle(target, rate.value()) },
                rate = {
                    if (active(target)) {
                        preferred = it
                        if (status.selected) audio.speed(target, it.value())
                    }
                },
                frame = LocalVoiceFrame.current?.let { frame -> { wave -> frame(target, audio, wave) } },
            )
        voiceBubbleView(note, head, actions, modifier, transcript)
    }

    private fun maySample(): Boolean = host.attachedTo(owner) && owner.state.value.allowsMedia()

    private fun VoiceRate.value(): Float =
        when (this) {
            VoiceRate.NORMAL -> NORMAL
            VoiceRate.QUICK -> QUICK
            VoiceRate.DOUBLE -> DOUBLE
        }

    private fun Float.toVoiceRate() = VoiceRate.entries.firstOrNull { it.value() == this } ?: VoiceRate.NORMAL

    private companion object {
        const val ZERO = 0
        const val START = 0L
        const val MILLIS = 1000L
        const val NORMAL = 1f
        const val QUICK = 1.5f
        const val DOUBLE = 2f
    }
}
