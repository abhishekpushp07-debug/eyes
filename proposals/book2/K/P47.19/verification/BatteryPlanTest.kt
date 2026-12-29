package studio.verification

import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class BatteryPlanTest {
    private val standard = BatterySample(Graphics.STANDARD, "fixture", "A", 100, true, true, true, 2, 12_000L, 900_000L)
    private val lighter = standard.copy(mode = Graphics.LIGHTER, runId = "B", screenMillis = 1_800_000L)

    private fun plan(status: Int, vararg args: String): List<String> {
        val command = ProcessBuilder("/bin/sh", System.getProperty("battery.script"), *args)
        command.environment().clear()
        command.environment()["PATH"] = "/dev/null"
        val process = command.redirectErrorStream(true).start()
        val lines = process.inputStream.bufferedReader().use { it.readLines() }
        assertEquals(status, process.waitFor(), lines.toString())
        return lines
    }

    @Test fun fourPassesWithSeparateBaselines() {
        val rows = plan(0, "--dry-run")
        assertEquals("dry-run only | Floor | unplugged | fixed manual brightness | saver off", rows[0])
        assertEquals(
            "record phone, brightness and distinct run ID per mode | planned budget, not yet measured", rows[1],
        )
        val steps = listOf(
            "verify mode, power and brightness",
            "reset battery statistics",
            "mini day 1\tpass 1",
            "mini day 1\tpass 2",
            "read app drain (uAh) and screen time (ms)",
            "verify uninterrupted conditions and report mAh per 30 min",
        )
        assertEquals(listOf("standard", "lighter").flatMap { mode -> steps.map { "$mode\t$it" } }, rows.drop(2))
    }

    @Test fun noDefaultOrLivePath() {
        val usage = listOf("usage: battery.sh --dry-run")
        assertEquals(usage, plan(2))
        assertEquals(usage, plan(2, "--live"))
        assertEquals(usage, plan(2, "--dry-run", "--live"))
    }

    @Test fun preserveRawSamplesAndNormalizeEachModeSeparately() {
        val report = batteryReport(standard, lighter)
        assertEquals(listOf(standard, lighter), report.map { it.first })
        assertEquals(listOf("24.000000", "12.000000"), report.map { it.second.toPlainString() })
        val max = standard.copy(appDrainMicroAh = Long.MAX_VALUE, screenMillis = Long.MAX_VALUE)
        assertEquals("1800.000000", batteryReport(max, lighter).first().second.toPlainString())
        assertEquals(0, batteryReport(standard.copy(appDrainMicroAh = 0), lighter).first().second.signum())
    }

    @Test fun rejectIncompleteOrIncomparableReadings() {
        for (bad in listOf(
            standard, lighter.copy(phone = "different"), lighter.copy(runId = ""), lighter.copy(brightness = 99),
            lighter.copy(runId = standard.runId), lighter.copy(saverOffThroughout = false),
            lighter.copy(unpluggedThroughout = false), lighter.copy(fixedBrightnessThroughout = false),
            lighter.copy(completedPasses = 1), lighter.copy(completedPasses = 3),
            lighter.copy(screenMillis = 0), lighter.copy(screenMillis = -1), lighter.copy(appDrainMicroAh = -1),
        )) {
            assertFailsWith<IllegalArgumentException> { batteryReport(standard, bad) }
        }
        assertFailsWith<IllegalArgumentException> { batteryReport(lighter, standard) }
    }
}
