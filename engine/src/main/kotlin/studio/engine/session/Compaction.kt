package studio.engine.session

import studio.engine.save.SaveFile
import studio.engine.save.SavedJournal
import studio.engine.world.EpisodeKey
import studio.engine.world.Status
import studio.engine.world.World
import studio.kernel.Hash
import studio.kernel.WallClock
import studio.script.model.CanonicalJson
import studio.script.model.ir.EpisodePack
import studio.script.model.pack.TitlePack

/** Count whole foreground seconds without rounding each short interval separately. */
internal class PlayTime(
    private val clock: WallClock,
    private val startSeconds: Long = ZERO,
) {
    private var activeSince: Long? = clock.monotonicMs()
    private var foreground = ZERO

    val seconds: Long get() = startSeconds + (foreground + current()) / SECOND

    fun pause() {
        foreground += current()
        activeSince = null
    }

    fun resume() {
        if (activeSince == null) activeSince = clock.monotonicMs()
    }

    private fun current(): Long = activeSince?.let { (clock.monotonicMs() - it).coerceAtLeast(ZERO) } ?: ZERO
}

internal class SessionTime(
    private val clock: WallClock,
    file: SaveFile,
) {
    private var key: EpisodeKey? = file.current?.key
    private var timer = PlayTime(clock, file.current?.playSeconds ?: ZERO)

    fun elapsed(
        episode: EpisodeKey,
        paused: Boolean,
    ): Long {
        if (key != episode) {
            key = episode
            timer = PlayTime(clock)
        }
        if (paused) timer.pause() else timer.resume()
        return timer.seconds
    }
}

/** The VM can reach the lock before it is visible. Compact only after the director finishes. */
internal fun SaveFile.compact(
    title: TitlePack,
    pack: EpisodePack,
    world: World,
): SaveFile {
    val episode = current ?: return this
    if (!episode.director.ended || world.status != Status.ENDED) return this
    val result = checkNotNull(world.result)
    val journal = CanonicalJson.encode(SavedJournal, episode.journal)
    val finished =
        result.copy(
            playSeconds = episode.playSeconds,
            journalHash = Hash.fnv1a64(journal.decodeToString()),
            replay = ReplayCodes(title, pack, result).record(episode),
            edition = pack.header.structureHash,
        )
    return copy(current = null, season = season.record(finished))
}

private const val ZERO = 0L
private const val SECOND = 1_000L
