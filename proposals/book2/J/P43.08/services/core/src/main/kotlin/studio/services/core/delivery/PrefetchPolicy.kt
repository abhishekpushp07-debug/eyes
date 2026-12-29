package studio.services.core.delivery

/** A single snapshot from the coordinator. Only the installed catalogue selects versions and file order. */
object PrefetchPolicy {
    enum class Trigger { Entered, Finished, ForegroundBetweenChapters, CurrentRequested, Retry }
    enum class Network { Offline, Metered, Unmetered }
    enum class Status { Missing, Staged, Verified, Blocked, IntegrityFailure }
    data class FileKey(val title: String, val chapter: Int, val name: String, val version: String)
    data class Asset(val key: FileKey, val status: Status, val fits: Boolean = true)
    data class Facts(
        val trigger: Trigger,
        val title: String,
        val chapter: Int,
        val epoch: Long,
        val catalogue: Map<Int, List<Asset>>,
        val completed: Set<Pair<String, Int>>,
        val network: Network,
        val allowMetered: Boolean = false,
    )
    data class Transfer(val file: FileKey, val current: Boolean, val fits: Boolean = true, val retry: Boolean = false)
    sealed interface Decision {
        data object Idle : Decision
        data class Fetch(val file: FileKey, val current: Boolean) : Decision
        data class CancelPartial(val file: FileKey) : Decision
        data class Promote(val file: FileKey) : Decision
    }

    private fun Facts.files(n: Int) = catalogue[n]?.takeIf { list ->
        title.isNotBlank() && list.isNotEmpty() && list.distinctBy { it.key.name }.size == list.size && list.all {
            it.key.title == title && it.key.chapter == n && it.key.name.isNotBlank() &&
                it.key.version.isNotBlank() && it.key.version == list.first().key.version
        }
    }

    private fun Facts.finished(n: Int) = completed.any { it.first == title && it.second == n }

    private fun Facts.unlocked(n: Int = chapter) = n > 0 && (n == 1 || finished(n - 1))

    /** Existing access checks for release, ownership and cadence must also pass upstream. */
    fun ready(facts: Facts) = with(facts) { unlocked() && files(chapter)?.all { it.status == Status.Verified } == true }

    fun decide(facts: Facts, active: Transfer? = null, once: FileKey? = null): Decision = with(facts) {
        fun allowed(key: FileKey, current: Boolean) = network == Network.Unmetered ||
            network == Network.Metered && (allowMetered || current && key == once)
        if (active != null && (!active.fits || !allowed(active.file, active.current))) {
            return Decision.CancelPartial(active.file)
        }
        val expected = if (active?.retry == true) Status.IntegrityFailure else Status.Missing
        if (active?.current == true) {
            if (active.file.title == title) {
                val original = files(active.file.chapter)?.firstOrNull { it.status != Status.Verified }
                if (!unlocked(active.file.chapter) || original?.key != active.file || !original.fits ||
                    original.status != expected) {
                    return Decision.CancelPartial(active.file)
                }
            }
            return Decision.Idle
        }
        val current = when (trigger) {
            Trigger.CurrentRequested, Trigger.Retry -> true
            Trigger.Entered -> if (ready(this)) false else return Decision.Idle
            Trigger.Finished, Trigger.ForegroundBetweenChapters -> false
        }
        if (trigger == Trigger.Finished || trigger == Trigger.ForegroundBetweenChapters) {
            if (!finished(chapter)) return Decision.Idle
        }
        if (!unlocked() || !current && chapter == Int.MAX_VALUE) return Decision.Idle
        val n = if (current) chapter else chapter + 1
        val target = files(n)?.firstOrNull { it.status != Status.Verified }
        if (active != null && (active.file != target?.key || !target.fits || target.status != expected)) {
            return Decision.CancelPartial(active.file)
        }
        if (target == null || !target.fits || !allowed(target.key, current)) return Decision.Idle
        val needed = if (trigger == Trigger.Retry) Status.IntegrityFailure else Status.Missing
        if (target.status != needed) return Decision.Idle
        when {
            active == null -> Decision.Fetch(target.key, current)
            current -> Decision.Promote(target.key)
            else -> Decision.Idle
        }
    }
}
