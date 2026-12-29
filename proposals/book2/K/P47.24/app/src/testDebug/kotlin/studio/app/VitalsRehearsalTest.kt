package studio.app

import java.io.File
import org.junit.Test
import studio.app.debug.VitalsRehearsal
import studio.app.debug.VitalsRehearsal.Read
import studio.platform.exit.ExitKind
import studio.platform.exit.ExitKind.Crash
import studio.platform.exit.ExitKind.NativeCrash
import studio.platform.exit.ExitKind.NotResponding

class VitalsRehearsalTest {
    private fun report(vararg sessions: List<ExitKind>) = Read(sessions.asList()).let { read ->
        requireNotNull(VitalsRehearsal.summarize(read) { read })
    }

    @Test fun tenSessionsOneCrash() {
        val sessions = List(10) { if (it == 4) listOf(Crash) else emptyList() }
        val result = report(*sessions.toTypedArray())
        check(result.display() == "Since install (10 sessions) | crash-free 90.0% | stall-free 100.0%")
    }

    @Test fun countAffectedSessionsSeparatelyFromExits() {
        val result = report(listOf(Crash, NativeCrash, NativeCrash, NotResponding, NotResponding), emptyList())
        check(result.sessions == 2L && result.crashFree == 1L && result.stallFree == 1L)
        check(result.exits[Crash] == 1L && result.exits[NativeCrash] == 2L && result.exits[NotResponding] == 2L)
    }

    @Test fun nativeCrashAndStallAreIndependent() {
        check(report(listOf(NativeCrash)).display().endsWith("crash-free 0.0% | stall-free 100.0%"))
        check(report(listOf(NotResponding)).display().endsWith("crash-free 100.0% | stall-free 0.0%"))
    }

    @Test fun memoryAndOtherExitsAreNeither() {
        val result = report(listOf(ExitKind.LowMemory, ExitKind.MemoryLimit, ExitKind.Other))
        check(result.crashFree == 1L && result.stallFree == 1L && result.exits.values.sum() == 3L)
    }

    @Test fun noSessionsMeansNoRates() {
        check(report().display() == "Since install (0 sessions) | crash-free unavailable | stall-free unavailable")
    }

    @Test fun unknownSessionWithholdsEntireSummary() {
        val read = Read(listOf(listOf(Crash), null))
        check(VitalsRehearsal.summarize(read) { error("incomplete") } == null)
    }

    @Test fun reconfirmAfterLastSessionAndRejectReplacementOrInterruption() {
        var drained = false
        val sessions = sequence {
            yield(listOf(Crash))
            yield(emptyList())
            drained = true
        }.asIterable()
        val read = Read(sessions)
        check(VitalsRehearsal.summarize(read) {
            check(drained)
            Read(sessions)
        } == null)
        check(VitalsRehearsal.summarize(read) { null } == null)
        val first = VitalsRehearsal.summarize(read) { read }
        check(first?.sessions == 2L && first == VitalsRehearsal.summarize(read) { read })
    }

    @Test fun debugClassesExcludedFromSyntheticRelease() {
        val path = requireNotNull(System.getProperty("variants"))
        val release = File(path, "release")
        val debug = File(path, "debug")
        check(File(release, "fixture/Host.class").isFile && File(debug, "fixture/Host.class").isFile)
        check(File(debug, "studio/app/debug/VitalsRehearsal.class").isFile)
        check(release.walkTopDown().none { it.name.startsWith("VitalsRehearsal") })
    }
}
