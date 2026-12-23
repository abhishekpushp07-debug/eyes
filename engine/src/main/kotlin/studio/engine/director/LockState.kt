package studio.engine.director

import studio.engine.vm.Emit
import studio.script.model.PacingProfile

/** A mid-story lock keeps its line until unlock. Only the final lock also carries an ending. */
internal fun Emit.Locked.lockState(): LockState =
    LockState(text = text, ending = if (endsEpisode) EpisodeEnding(text) else null)

internal val PacingProfile.endHoldMs: Long get() = lockHoldMs

internal val PacingProfile.minimumLockMs: Long get() = lockHoldMs
