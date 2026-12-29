package studio.platform.exit

enum class ExitKind { Crash, NativeCrash, NotResponding, LowMemory, MemoryLimit, Other }
data class ExitRecord(val kind: ExitKind, val day: Int, val frames: List<String>)

internal enum class StopReason {
    Crash, NativeCrash, NotResponding, LowMemory, MemoryLimit, UserRequested, Update, Other
}

// Transient input. Do not log descriptions, traces or precise timestamps.
internal class HistoryExit(
    val atMillis: Long,
    val reason: StopReason,
    val description: String? = null,
    val trace: String? = null
)

internal data class ExitSummary(val records: List<ExitRecord>, val userClosures: Int, val updates: Int)

// Local selection only. Apply the trusted cutoff before reducing incident times to days.
internal class DiagnosticsWindow<Grant : Any>(private val grant: Grant, private val afterMillis: Long) {
    fun read(
        previousReadMillis: Long,
        readMillis: Long,
        history: List<HistoryExit>?,
        guardCrashMillis: Long? = null,
        currentWindow: () -> DiagnosticsWindow<Grant>?,
        currentGrant: () -> Grant?
    ): ExitSummary? {
        fun active() = currentGrant() === grant && currentWindow() === this
        val lower = maxOf(previousReadMillis, afterMillis)
        if (afterMillis < 0 || readMillis < lower || !active()) return null
        val summary = readExits(lower, readMillis, history, guardCrashMillis)
        return summary.takeIf { active() }
    }
}

private const val LIMIT_MARKER = "per-app memory limit exceeded"

internal fun readExits(
    previousReadMillis: Long,
    readMillis: Long,
    history: List<HistoryExit>?,
    guardCrashMillis: Long? = null
): ExitSummary {
    val entries = history ?: listOfNotNull(guardCrashMillis?.let { HistoryExit(it, StopReason.Crash) })
    val records = mutableListOf<ExitRecord>()
    var userClosures = 0
    var updates = 0
    for (exit in entries) {
        if (exit.atMillis < 0 || exit.atMillis <= previousReadMillis || exit.atMillis > readMillis) continue
        val day = exit.atMillis / 86_400_000L
        if (day > Int.MAX_VALUE) continue
        val kind = when (exit.reason) {
            StopReason.UserRequested -> {
                userClosures++
                continue
            }
            StopReason.Update -> {
                updates++
                continue
            }
            StopReason.Crash -> ExitKind.Crash
            StopReason.NativeCrash -> ExitKind.NativeCrash
            StopReason.NotResponding -> ExitKind.NotResponding
            StopReason.MemoryLimit -> ExitKind.MemoryLimit
            StopReason.LowMemory, StopReason.Other -> when {
                exit.description?.trim().equals(LIMIT_MARKER, ignoreCase = true) -> ExitKind.MemoryLimit
                exit.reason == StopReason.LowMemory -> ExitKind.LowMemory
                else -> ExitKind.Other
            }
        }
        val frames = if (kind == ExitKind.NotResponding) mainFrames(exit.trace) else emptyList()
        records.add(ExitRecord(kind, day.toInt(), frames))
    }
    return ExitSummary(records, userClosures, updates)
}

private val frame = Regex("""[A-Za-z_$][A-Za-z0-9_$.]*\.[A-Za-z_$][A-Za-z0-9_$]*""")

private fun mainFrames(trace: String?): List<String> {
    if (trace == null) return emptyList()
    return trace.take(65536).lineSequence().map { it.trim() }
        .dropWhile { !it.startsWith("\"main\" ") && it != "\"main\"" }.drop(1)
        .takeWhile { it.isNotEmpty() && !it.startsWith('"') }
        .filter { it.startsWith("at ") && '(' in it }
        .map { it.removePrefix("at ").substringBefore('(').trimEnd() }
        .filter { it.length <= 256 && frame.matches(it) }
        .take(8).toList()
}
