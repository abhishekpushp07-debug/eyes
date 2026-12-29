package studio.ui.hub.beta

import java.io.File
import java.io.IOException
import java.io.InterruptedIOException
import java.nio.channels.ClosedByInterruptException
import java.nio.file.Files
import java.nio.file.LinkOption.NOFOLLOW_LINKS
import java.nio.file.Path
import java.nio.file.StandardOpenOption.CREATE_NEW
import java.nio.file.StandardOpenOption.WRITE

data class FeedbackHandoff(val state: State, val cleanupPending: Boolean = false) {
    enum class State { Rejected, Unavailable, Cancelled, Accepted }
}

/** Explicit share action. The local chooser borrows this one file until it returns and retains no path. */
fun BetaFeedback.offerFeedback(
    shown: BetaFeedback.Preview,
    current: BetaFeedback.Revision?,
    directory: File,
    choose: (File) -> Boolean
): FeedbackHandoff {
    val confirmed = synchronized(this) { confirm(shown, current) }
        ?: return FeedbackHandoff(FeedbackHandoff.State.Rejected)
    val staging = local {
        val root = directory.toPath()
        if (Files.isDirectory(root, NOFOLLOW_LINKS)) Files.createTempDirectory(root, "feedback-") else null
    } ?: return FeedbackHandoff(FeedbackHandoff.State.Unavailable)

    var owned: Path? = null
    val state: FeedbackHandoff.State
    val cleaned: Boolean
    try {
        val file = local {
            val path = staging.resolve(confirmed.name)
            Files.newOutputStream(path, CREATE_NEW, WRITE).use {
                owned = path
                it.write(confirmed.text.encodeToByteArray())
            }
            path.toFile()
        }
        state = when {
            file == null -> FeedbackHandoff.State.Unavailable
            choose(file) -> FeedbackHandoff.State.Accepted
            else -> FeedbackHandoff.State.Cancelled
        }
    } finally {
        cleaned = cleanup(staging, owned)
    }
    return FeedbackHandoff(state, !cleaned)
}

private inline fun <T> local(action: () -> T?): T? = try {
    action()
} catch (failure: InterruptedIOException) {
    throw failure
} catch (failure: ClosedByInterruptException) {
    throw failure
} catch (_: IOException) {
    null
} catch (_: SecurityException) {
    null
}

// Never recurse or let a cleanup failure mask an exception from the chooser.
private fun cleanup(staging: Path, owned: Path?): Boolean = try {
    if (!Files.isDirectory(staging, NOFOLLOW_LINKS)) {
        false
    } else {
        if (owned != null) Files.deleteIfExists(owned)
        Files.delete(staging)
        true
    }
} catch (_: IOException) {
    false
} catch (_: SecurityException) {
    false
}
