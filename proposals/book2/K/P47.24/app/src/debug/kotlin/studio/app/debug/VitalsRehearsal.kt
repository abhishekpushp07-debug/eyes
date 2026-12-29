package studio.app.debug

import java.util.Locale
import studio.platform.exit.ExitKind

/** One complete, nonoverlapping session roster since install. Never join records by day or frame. */
internal object VitalsRehearsal {
    class Read(val sessions: Iterable<List<ExitKind>?>)

    data class Summary(
        val sessions: Long,
        val crashFree: Long,
        val stallFree: Long,
        val exits: Map<ExitKind, Long>,
    ) {
        private fun percent(free: Long): String =
            if (sessions == 0L) "unavailable" else String.format(Locale.ROOT, "%.1f%%", 100.0 * free / sessions)

        fun display(): String = "Since install ($sessions sessions) | crash-free ${percent(crashFree)} | " +
            "stall-free ${percent(stallFree)}"
    }

    /** Publish only after the source reconfirms this exact read, including empty sessions and the tail. */
    fun summarize(read: Read, confirm: () -> Read?): Summary? {
        var sessions = 0L
        var crashFree = 0L
        var stallFree = 0L
        val exits = ExitKind.entries.associateWith { 0L }.toMutableMap()
        for (kinds in read.sessions) {
            if (kinds == null) return null
            var crash = false
            var stall = false
            for (kind in kinds) {
                exits[kind] = exits.getValue(kind) + 1L
                when (kind) {
                    ExitKind.Crash, ExitKind.NativeCrash -> crash = true
                    ExitKind.NotResponding -> stall = true
                    ExitKind.LowMemory, ExitKind.MemoryLimit, ExitKind.Other -> Unit
                }
            }
            sessions++
            if (!crash) crashFree++
            if (!stall) stallFree++
        }
        if (confirm() !== read) return null
        return Summary(sessions, crashFree, stallFree, exits.toMap())
    }
}
