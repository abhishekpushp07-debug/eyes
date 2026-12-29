package studio.platform

import java.lang.reflect.Modifier
import org.junit.Test
import studio.platform.exit.*

class CrashScrubTest {
    private val context = CrashContext(2, 1, CrashModel.SampleModel, 34, CrashTier.Low, false, CrashTitle.SampleA, 1)
    private val crash = ExitRecord(ExitKind.Crash, 13, emptyList())
    private val symbol = "studio.sample.Main.run"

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
