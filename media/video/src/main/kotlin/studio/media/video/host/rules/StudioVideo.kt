package studio.media.video.host.rules

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import studio.media.video.api.ClipPlayback
import studio.media.video.api.ClipRef
import studio.media.video.api.ClipRole
import studio.media.video.api.ClipSequence
import studio.media.video.api.VideoEngine
import studio.media.video.api.granted
import java.util.EnumMap

/** What the engine borrows from the app. */
internal class VideoHost(
    val decks: Decks,
    val voice: FilmVoice,
    val nowMs: () -> Long,
    val log: (String) -> Unit,
)

/**
 * The one owner of the decoders. There are never more of them than permits, not even while one film takes the place of
 * another: those that lose theirs give it back first, the least important before the others. A film that nobody sees or
 * that cannot run leaves its permit to the next.
 */
public class StudioVideo internal constructor(
    permits: Int,
    internal val host: VideoHost,
) : VideoEngine,
    AutoCloseable {
    private val permits = MutableStateFlow(permits)
    private var allowed = permits
    private val films = EnumMap<ClipRole, FilmPlayback>(ClipRole::class.java)
    internal var visible: Boolean = true
        private set
    override val decoders: StateFlow<Int> = this.permits.asStateFlow()

    /** Heat, memory or another app take a decoder away or give one back. */
    public fun permit(count: Int) {
        permits.value = maxOf(permits.value, count)
        allowed = count
        share()
        permits.value = allowed
    }

    /** The background pauses and frees everything. Back in front the pictures return, standing. */
    public fun foreground(visible: Boolean) {
        if (this.visible == visible) return
        this.visible = visible
        films.values.toList().forEach { if (visible) it.wake() else it.pause() }
        share()
        if (!visible) host.decks.trim()
    }

    /** Memory is short: every film goes on as stills until the player next presses play. */
    public fun pressure() {
        ClipRole.entries.reversed().forEach { films[it]?.tire() }
        host.decks.trim()
    }

    override fun open(
        clip: ClipRef,
        role: ClipRole,
    ): ClipPlayback {
        val ready = films[ClipRole.NEXT]?.takeIf { role == ClipRole.MAIN && it.clip == clip }
        if (ready != null) films.remove(ClipRole.NEXT)
        return install(role, ready ?: FilmPlayback(clip, false, this))
    }

    override fun sequence(
        first: ClipRef,
        loop: Boolean,
    ): ClipSequence = install(ClipRole.MAIN, FilmPlayback(first, loop, this))

    override fun close() {
        ClipRole.entries.reversed().forEach { films[it]?.close() }
        host.decks.trim()
    }

    internal fun at(role: ClipRole): FilmPlayback? = films[role]

    private fun install(
        role: ClipRole,
        film: FilmPlayback,
    ): FilmPlayback {
        films.put(role, film)?.close()
        share()
        return film
    }

    internal fun closed(film: FilmPlayback) {
        if (films.values.remove(film)) share()
    }

    /** Every step looks anew: whoever hears of a change may open and close films at once. */
    internal fun share() {
        ClipRole.entries.reversed().forEach { if (it !in granted()) films[it]?.drop() }
        ClipRole.entries.forEach { films[it]?.seat(it, it in granted()) }
        ClipRole.entries.forEach { films[it]?.publish() }
    }

    private fun granted() = if (visible) films.filterValues { it.wants }.keys.granted(allowed) else emptySet()
}
