package studio.platform

import studio.platform.exit.*

object ExitReasonsTest {
    @JvmStatic
    fun main(args: Array<String>) {
        val day = 86_400_000L
        val trace = """
            "worker" tid=2
              at test.Worker.run(Worker.kt:9)
            "main" tid=1
              at test.First.call (First.kt:9)
              at test.Second.run(/tmp/Second.kt:12)
              at malformed input()
            "other" tid=3
              at test.Other.run(Other.kt:2)
        """.trimIndent()
        val entries = StopReason.entries.map { HistoryExit(day, it, trace = trace) }
        val report = readExits(day - 1, day, entries, guardCrashMillis = day)
        check(report.records.map { it.kind } == ExitKind.entries)
        check(report.userClosures == 1 && report.updates == 1)
        check(report.records.all { it.day == 1 })
        check(report.records.flatMap { it.frames } == listOf("test.First.call", "test.Second.run"))
        check(report.records.single { it.kind == ExitKind.NotResponding }.frames.size == 2)
        check(readExits(day, day + 1, entries) == ExitSummary(emptyList(), 0, 0))
        check(readExits(0, day - 1, entries).records.isEmpty())
        check(readExits(0, day, null, day).records == listOf(ExitRecord(ExitKind.Crash, 1, emptyList())))
        check(readExits(0, day, emptyList(), day).records.isEmpty())
        check(readExits(day, day + 1, null, day).records.isEmpty())
        descriptionsAndFrames()
        retirement()
        diagnosticsWindow()
        println("ExitReasonsTest PASS 6 kinds, 2 exclusions, bounds, guard, descriptions, ANR and 15 window checks")
    }

    private data class Grant(val day: Int)

    private fun retirement() {
        val original = Grant(0)
        val old = DiagnosticsWindow(original, 10)
        var grant: Grant? = original
        var window: DiagnosticsWindow<Grant>? = old
        val retirements = listOf<() -> Unit>(
            { window = null }, // Deletion pending.
            { window = DiagnosticsWindow(original, 20) }, // Deletion finished with the same grant.
            { grant = null }, // Opt-out.
            { grant = original.copy() } // Same-day regrant.
        )
        for (retire in retirements) {
            grant = original
            window = old
            val history = object : AbstractList<HistoryExit>() {
                override val size = 1
                override fun get(index: Int): HistoryExit {
                    check(grant === original && window === old)
                    retire()
                    return HistoryExit(11, StopReason.Crash)
                }
            }
            fun read() = old.read(0, 21, history, currentWindow = { window }, currentGrant = { grant })
            check(read() == null && (grant !== original || window !== old))
            check(read() == null)
        }
    }

    private fun diagnosticsWindow() {
        val grant = Grant(0)
        val old = DiagnosticsWindow(grant, 10)
        val fresh = DiagnosticsWindow(grant, 20)
        val entries = listOf(
            HistoryExit(11, StopReason.Crash), HistoryExit(19, StopReason.UserRequested),
            HistoryExit(20, StopReason.Update), HistoryExit(21, StopReason.LowMemory)
        )
        val empty = ExitSummary(emptyList(), 0, 0)
        val memory = ExitRecord(ExitKind.LowMemory, 0, emptyList())
        check(old.read(0, 21, null, 11, { fresh }, { grant }) == null)
        check(fresh.read(0, 21, entries, null, { fresh }, { grant }) == ExitSummary(listOf(memory), 0, 0))
        check(fresh.read(21, 22, entries, null, { fresh }, { grant }) == empty)
        check(fresh.read(0, 21, null, 20, { fresh }, { grant }) == empty)
        check(fresh.read(0, 21, null, 21, { fresh }, { grant })?.records?.single()?.kind == ExitKind.Crash)
        check(fresh.read(0, 19, entries, null, { fresh }, { grant }) == null)
        val invalid = DiagnosticsWindow(grant, -1)
        check(invalid.read(0, 21, entries, null, { invalid }, { grant }) == null)
    }

    private fun descriptionsAndFrames() {
        val marker = " Per-app memory limit exceeded "
        fun record(reason: StopReason, text: String? = null, trace: String? = null) =
            readExits(0, 2, listOf(HistoryExit(1, reason, text, trace))).records.singleOrNull()
        check(record(StopReason.Other, marker)?.kind == ExitKind.MemoryLimit)
        check(record(StopReason.LowMemory, marker)?.kind == ExitKind.MemoryLimit)
        check(record(StopReason.Other, "never $marker")?.kind == ExitKind.Other)
        check(record(StopReason.UserRequested, marker) == null)
        check(record(StopReason.Update, marker) == null)
        check(record(StopReason.NotResponding)?.frames?.isEmpty() == true)
        val trace = "\"main\" tid=1\n" + (1..12).joinToString("\n") { "at demo.Class.f$it(File.kt:1)" }
        check(record(StopReason.NotResponding, trace = trace)?.frames == (1..8).map { "demo.Class.f$it" })
        check(record(StopReason.NotResponding, trace = "x".repeat(65536) + "\n" + trace)?.frames?.isEmpty() == true)
    }
}
