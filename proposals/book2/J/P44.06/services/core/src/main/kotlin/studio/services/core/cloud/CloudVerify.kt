package studio.services.core.cloud

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import studio.engine.save.SaveCodec
import studio.engine.save.SaveFile
import studio.kernel.Outcome
import studio.kernel.ProblemCode
import studio.kernel.TitleId

/** Inspect an exclusively owned download. No installation or local save writer is available here. */
public object CloudVerify {
    private const val LIMIT = 256 * 1024

    public enum class Reason { TooLarge, Corrupt, UpdateRequired, WrongTitle, ReplayMismatch }

    public enum class Replay { Matches, Mismatch, Unavailable }

    public sealed interface Report {
        public data class Refused(val reason: Reason, val quarantined: Boolean) : Report
        public data object Pending : Report
        public data object Matched : Report
    }

    /** Keep one offer and one local revision on the serialized owner. Callbacks are read-only except quarantine. */
    public suspend fun inspectOffer(
        title: TitleId,
        offer: CloudOffer,
        selected: () -> Boolean,
        quarantine: suspend (ByteArray) -> Unit,
        replay: suspend (SaveFile) -> Replay,
    ): Report {
        fun current(): Boolean = selected() && offer.isCurrent()
        currentCoroutineContext().ensureActive()
        if (offer.title != title || offer.meta == null || !current()) return Report.Pending
        val result = offer.download()
        currentCoroutineContext().ensureActive()
        if (result !is CloudResult.Success || !current()) return Report.Pending
        val report = inspect(title, result.value, quarantine, replay)
        currentCoroutineContext().ensureActive()
        return if (current()) report else Report.Pending
    }

    /** Replay must be read-only and compare the claimed season. A restart never counts as a match. */
    public suspend fun inspect(
        title: TitleId,
        bytes: ByteArray,
        quarantine: suspend (ByteArray) -> Unit,
        replay: suspend (SaveFile) -> Replay,
    ): Report = withContext(Dispatchers.Default) {
        suspend fun refuse(reason: Reason): Report.Refused {
            ensureActive()
            val kept = try {
                quarantine(bytes)
                true
            } catch (cancel: CancellationException) {
                throw cancel
            } catch (_: Exception) {
                false
            }
            ensureActive()
            return Report.Refused(reason, kept)
        }

        if (bytes.size >= LIMIT) return@withContext refuse(Reason.TooLarge)
        val decoded = SaveCodec.decode(bytes)
        ensureActive()
        when (decoded) {
            is Outcome.Err -> {
                val newer = decoded.problems.any { it.code == ProblemCode.SAVE_FORMAT_TOO_NEW }
                refuse(if (newer) Reason.UpdateRequired else Reason.Corrupt)
            }
            is Outcome.Ok -> {
                if (decoded.value.titleId != title) return@withContext refuse(Reason.WrongTitle)
                val result = try {
                    replay(decoded.value)
                } catch (cancel: CancellationException) {
                    throw cancel
                } catch (_: Exception) {
                    Replay.Unavailable
                }
                ensureActive()
                when (result) {
                    Replay.Unavailable -> Report.Pending
                    Replay.Mismatch -> refuse(Reason.ReplayMismatch)
                    Replay.Matches -> Report.Matched
                }
            }
        }
    }
}
