package studio.platform

import java.lang.reflect.Modifier
import org.junit.Test
import studio.platform.exit.*

class CrashScrubTest {
    private val context = CrashContext(2, 1, CrashModel.SampleModel, 34, CrashTier.Low, false, CrashTitle.SampleA, 1)
    private val crash = ExitRecord(ExitKind.Crash, 13, emptyList())
    private val symbol = "studio.sample.Main.run"
    private data class Grant(val day: Int)
    private val original = Grant(0)
    private var grant: Grant? = original
    private var window: DiagnosticsWindow<Grant>? = DiagnosticsWindow(original, 10)

    private fun capture(
        at: Long = 11,
        history: List<HistoryExit>? = null,
        stack: List<StackTraceElement> = emptyList()
    ) = PendingCrash.capture(context, 0, 30, history, at, "SampleException", stack, { window }, { grant })

    @Test fun delayedGuardIsScrubbedAtCaptureAndTakenOnce() {
        val stack = mutableListOf(StackTraceElement("studio.sample.Main", "run", "/tmp/private", 2))
        val pending = checkNotNull(capture(stack = stack))
        stack.clear()
        val report = checkNotNull(pending.take())
        check(report.exception == "SampleException" && report.frames == listOf(symbol))
        check(pending.take() == null)
    }

    @Test fun sameDayRegrantCannotReleaseAnOldRecord() {
        val pending = checkNotNull(capture())
        val replacement = original.copy()
        grant = replacement
        check(grant == original && grant !== original && pending.take() == null)
        check(capture() == null)
        window = DiagnosticsWindow(replacement, 20)
        check(capture(20) == null && capture(21)?.take()?.kind == ExitKind.Crash)
    }

    @Test fun deletionWithUnchangedGrantRetiresHistory() {
        val before = listOf(HistoryExit(11, StopReason.NativeCrash))
        val blocked = checkNotNull(capture(history = before))
        val delayed = checkNotNull(capture(history = before))
        window = null
        check(blocked.take() == null && capture(history = before) == null)
        window = DiagnosticsWindow(original, 20)
        check(delayed.take() == null && capture(history = before) == null)
        check(capture(history = listOf(HistoryExit(20, StopReason.Crash))) == null)
        val after = listOf(HistoryExit(21, StopReason.LowMemory))
        check(capture(history = after)?.take()?.kind == ExitKind.LowMemory)
    }

    @Test fun postDeletionHistoryCannotBorrowAnEarlierGuard() {
        window = DiagnosticsWindow(original, 20)
        val history = listOf(HistoryExit(21, StopReason.Crash))
        val stack = listOf(StackTraceElement("studio.sample.Main", "run", null, 1))
        val mismatch = checkNotNull(capture(11, history, stack)?.take())
        check(mismatch.exception == null && mismatch.frames.isEmpty() && mismatch.otherFrames == 0)
        val match = checkNotNull(capture(21, history, stack)?.take())
        check(match.exception == "SampleException" && match.frames == listOf(symbol))
    }

    @Test fun withdrawalDiscardsSelectionAndRefusesCapture() {
        val pending = checkNotNull(capture())
        grant = null
        check(pending.take() == null && capture() == null)
        grant = original
        check(pending.take() == null)
    }

    @Test fun retirementWhileScrubbingDiscardsReport() {
        for (replaceWindow in listOf(true, false)) {
            val stack = object : AbstractList<StackTraceElement>() {
                override val size = 1
                override fun get(index: Int): StackTraceElement {
                    if (replaceWindow) window = DiagnosticsWindow(original, 20) else grant = original.copy()
                    return StackTraceElement("studio.sample.Main", "run", null, 1)
                }
            }
            window = DiagnosticsWindow(original, 10)
            check(capture(stack = stack) == null)
            check(if (replaceWindow) capture() == null else grant !== original)
        }
    }

    @Test fun oneContextRequiresOneMatchedIncident() {
        val anr = HistoryExit(11, StopReason.NotResponding, trace = "\"main\" tid=1\n at $symbol(/tmp/private)")
        check(capture(history = emptyList()) == null)
        check(capture(history = listOf(anr, HistoryExit(12, StopReason.Crash))) == null)
        val report = checkNotNull(capture(history = listOf(anr))?.take())
        check(report.kind == ExitKind.NotResponding && report.exception == null && report.frames == listOf(symbol))
    }

    @Test fun guardDropsPrivateData() {
        val line = "A synthetic line ends here."
        val log = "synthetic log entry"
        val save = "synthetic save fragment"
        val error = IllegalStateException(line).apply {
            stackTrace = arrayOf(
                StackTraceElement("studio.sample.Main", "run", "/tmp/$line", 3),
                StackTraceElement("outside.Library", "read", log, 8),
                StackTraceElement("studioSuffix.Bad", "write", save, 9),
                StackTraceElement("studio.fake.Bad", "run.now", null, 7)
            )
        }
        fun report(name: String) = checkNotNull(CrashReport.scrub(context, crash, name, error.stackTrace.toList()))
        val result = report(error.javaClass.name)
        check(result.context == context && result.kind == ExitKind.Crash)
        check(result.frames == listOf(symbol) && result.otherFrames == 3)
        check(result.exception == "java.lang.IllegalStateException")
        check(report("SampleException").exception == "SampleException")
        for (text in listOf(line, log, save, "/tmp/")) {
            check(text !in listOf(result.context, result.kind, result.frames, result.exception).joinToString())
        }
    }

    @Test fun namesOnlyAndImmutable() {
        val invalid = listOf("", "two words", "bad\nline", "a..b", ".x", "x.", "a.2", "/tmp/x", "a".repeat(257))
        for (name in invalid) check(CrashReport.scrub(context, crash, name)?.exception == null)
        val frames = invalid.map { "studio.sample.Main.$it" }.toMutableList()
        frames += listOf(symbol, "studio.A\$Nested.<init>", "third.party.Code.call", "studio..Type.run")
        val exit = crash.copy(frames = frames)
        val result = checkNotNull(CrashReport.scrub(context, exit))
        check(result.otherFrames == frames.size - 2)
        frames.clear()
        check(result.frames == listOf(symbol, "studio.A\$Nested.<init>"))
        check(runCatching { (result.frames as MutableList).add("bad input") }.isFailure)
        val capped = checkNotNull(CrashReport.scrub(context, crash.copy(frames = List(40) { symbol })))
        check(capped.frames == List(32) { symbol } && capped.otherFrames == 8)
    }

    @Test fun historyAndBounds() {
        val trace = "\"main\" tid=1\n  at $symbol(/tmp/path:1)\n  at other.Library.run(Native Method)"
        val anr = readExits(0, 2, listOf(HistoryExit(1, StopReason.NotResponding, trace = trace))).records.single()
        val report = checkNotNull(CrashReport.scrub(context, anr, "UnrelatedException"))
        check(report.exception == null && report.frames == listOf(symbol) && report.otherFrames == 1)
        for (kind in ExitKind.entries) check(CrashReport.scrub(context, crash.copy(kind = kind))?.kind == kind)
        for (invalid in listOf(context.copy(episode = 0), context.copy(episode = 256), context.copy(systemVersion = 0),
            context.copy(appVersion = -1), context.copy(buildId = -1))) {
            check(CrashReport.scrub(invalid, crash) == null)
        }
        check(CrashReport.scrub(context.copy(episode = 255), crash) != null)
    }

    @Test fun closedReport() {
        fun fields(type: Class<*>) = type.declaredFields.filterNot { Modifier.isStatic(it.modifiers) }
            .associate { it.name to it.genericType.typeName }
        check(fields(CrashReport::class.java) == mapOf(
            "context" to CrashContext::class.java.name, "kind" to ExitKind::class.java.name,
            "exception" to "java.lang.String", "frames" to "java.util.List<java.lang.String>", "otherFrames" to "int"
        ))
        check(fields(CrashContext::class.java) == mapOf(
            "appVersion" to "int", "buildId" to "int", "model" to CrashModel::class.java.name, "systemVersion" to "int",
            "tier" to CrashTier::class.java.name, "safeMode" to "boolean", "title" to CrashTitle::class.java.name,
            "episode" to "int"
        ))
        for (type in listOf(CrashModel::class.java, CrashTier::class.java, CrashTitle::class.java, ExitKind::class.java)) {
            check(type.isEnum && fields(type).isEmpty())
        }
    }
}
