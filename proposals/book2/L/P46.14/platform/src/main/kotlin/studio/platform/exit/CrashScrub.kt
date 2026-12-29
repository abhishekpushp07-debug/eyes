package studio.platform.exit

import java.util.Collections

// Synthetic closed catalogs pending approved build data.
enum class CrashModel { SampleModel, Other }
enum class CrashTier { Low, Mid, High }
enum class CrashTitle { SampleA, SampleB }

data class CrashContext(
    val appVersion: Int,
    val buildId: Int,
    val model: CrashModel,
    val systemVersion: Int,
    val tier: CrashTier,
    val safeMode: Boolean,
    val title: CrashTitle,
    val episode: Int
)

private val identifier = Regex("""[A-Za-z_$][A-Za-z0-9_$]*""")

private fun className(name: String): Boolean =
    name.length in 1..256 && name.split('.').all(identifier::matches)

private fun appFrame(owner: String, method: String): Boolean =
    owner.length + method.length < 256 && owner.startsWith("studio.") && className(owner) &&
        (identifier.matches(method) || method == "<init>" || method == "<clinit>")

class CrashReport private constructor(
    val context: CrashContext,
    val kind: ExitKind,
    val exception: String?,
    val frames: List<String>,
    val otherFrames: Int
) {
    companion object {
        // A matched local guard may supply class and stack. Never read messages, log lines or saves.
        fun scrub(
            context: CrashContext,
            exit: ExitRecord,
            exceptionClass: String? = null,
            stack: List<StackTraceElement> = emptyList()
        ): CrashReport? {
            if (context.appVersion < 0 || context.buildId < 0 ||
                context.systemVersion <= 0 || context.episode !in 1..255
            ) return null
            val crash = exit.kind == ExitKind.Crash
            val kept = mutableListOf<String>()
            val count = if (crash && stack.isNotEmpty()) {
                for (frame in stack) {
                    if (kept.size == 32) break
                    if (appFrame(frame.className, frame.methodName)) kept += "${frame.className}.${frame.methodName}"
                }
                stack.size
            } else {
                for (symbol in exit.frames) {
                    if (kept.size == 32) break
                    if (symbol.length > 256) continue
                    if (appFrame(symbol.substringBeforeLast('.'), symbol.substringAfterLast('.'))) {
                        kept += symbol
                    }
                }
                exit.frames.size
            }
            val exception = exceptionClass?.takeIf { crash && className(it) }
            return CrashReport(context, exit.kind, exception, Collections.unmodifiableList(kept), count - kept.size)
        }
    }
}

// One matched incident on the app writer. Delay only the scrubbed report, never a raw record.
internal class PendingCrash private constructor(
    private var report: CrashReport?,
    private val active: () -> Boolean
) {
    fun take(): CrashReport? {
        val captured = report ?: return null
        report = null
        return captured.takeIf { active() }
    }

    companion object {
        fun <Grant : Any> capture(
            context: CrashContext,
            previousReadMillis: Long,
            readMillis: Long,
            history: List<HistoryExit>?,
            guardCrashMillis: Long? = null,
            exceptionClass: String? = null,
            stack: List<StackTraceElement> = emptyList(),
            currentWindow: () -> DiagnosticsWindow<Grant>?,
            currentGrant: () -> Grant?
        ): PendingCrash? {
            val window = currentWindow() ?: return null
            val grant = currentGrant() ?: return null
            fun active() = currentGrant() === grant && currentWindow() === window
            val event = if (history == null) null else history.singleOrNull() ?: return null
            val selected = window.read(
                previousReadMillis, readMillis, event?.let(::listOf), guardCrashMillis, currentWindow
            ) {
                currentGrant()?.takeIf { it === grant }
            } ?: return null
            val exit = selected.records.singleOrNull() ?: return null
            val scrubbed = if (event == null || event.atMillis == guardCrashMillis) {
                CrashReport.scrub(context, exit, exceptionClass, stack)
            } else CrashReport.scrub(context, exit)
            if (scrubbed == null || !active()) return null
            return PendingCrash(scrubbed, ::active)
        }
    }
}
