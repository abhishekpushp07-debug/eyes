package studio.media.video.api

import kotlinx.coroutines.flow.StateFlow

/**
 * In the order of their right to a decoder. With fewer decoders than open clips the later roles show stills, and a clip
 * without its window leaves its decoder to them until it has one again.
 */
public enum class ClipRole {
    /** What the player watches, and the only one that is heard. */
    MAIN,

    /** The silent other take, in step with the first. */
    SECOND,

    /** Waits on its first frame. Opening the same clip as [MAIN] takes it over with its picture already there. */
    NEXT,
}

/** The one home of moving pictures. Each role holds one clip: opening another closes the one before it. */
public interface VideoEngine {
    /** Pictures that may move at once: 0 stills only, 1 the rule, 2 where the phone can carry it. It can change. */
    public val decoders: StateFlow<Int>

    public fun open(
        clip: ClipRef,
        role: ClipRole = ClipRole.MAIN,
    ): ClipPlayback

    /** Takes the place of [ClipRole.MAIN]. */
    public fun sequence(
        first: ClipRef,
        loop: Boolean = false,
    ): ClipSequence
}

/** The roles that hold a decoder when the phone allows this many. */
internal fun Set<ClipRole>.granted(decoders: Int): Set<ClipRole> = sorted().take(maxOf(decoders, NO_DECODER)).toSet()

private const val NO_DECODER = 0
