import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class Arm64TrialTest {
    private fun csv(bytes: Long) = "MIN,MAX\n1,$bytes\n"
    private val script = SizeEntry("base.apk", "assets/titles/test/first.pack", 60_000L)
    private val dex = SizeEntry("base.apk", "classes.dex", 1_000L)
    private val app = CostOwner(":app")
    private val stores = listOf("store.a", "store.b", "store.c")
    private val shares = listOf(
        CostShare(script, app, script.bytes),
        CostShare(dex, app, 400),
        CostShare(dex, CostOwner(":one", stores[0]), 300),
        CostShare(dex, CostOwner(":two", stores[1]), 170),
        CostShare(dex, CostOwner(":two", stores[2]), 130),
    )
    private val fit = Arm64Trial(
        "arm64-v8a", csv(15_000_000), csv(17_000_000), csv(8_500_000),
        script.name, listOf(script, dex), shares.map { it.owner }.toSet(), stores.toSet(), shares,
        mapOf("z" to csv(14_999_100), "c" to csv(14_999_800), "a" to csv(14_999_100), "b" to csv(14_999_200)),
    )

    private fun rejects(trial: Arm64Trial) {
        assertFailsWith<IllegalArgumentException> { trial.sizeReport() }
    }

    @Test
    fun exactLimitsUseDownloadMaxAndPrintAllAttributedCosts() {
        val report = fit.sizeReport()
        for (line in listOf(
            "Arm64 download with first script (bytes) | 15000000",
            "Media increase (bytes) | 2000000",
            "3D increase (bytes) | 6500000",
            "| :app | 60400 |", "| :one | 300 |", "| :two | 300 |",
            "| store.a | 300 |", "| store.b | 170 |", "| store.c | 130 |",
        )) assertTrue(line in report.lines())
        assertEquals(report, fit.copy(shares = shares.reversed()).sizeReport())
    }

    @Test
    fun ranksTheTopThreeIndependentDownloadSavingsWithStableTies() {
        val report = fit.sizeReport().trim().lines()
        assertEquals(listOf("| a | 900 |", "| z | 900 |", "| b | 800 |"), report.takeLast(3))
        rejects(fit.copy(removalCsv = fit.removalCsv - "a" - "b"))
        rejects(fit.copy(removalCsv = fit.removalCsv + ("a" to fit.baseCsv)))
    }

    @Test
    fun aByteOverEitherLimitFails() {
        rejects(fit.copy(baseCsv = csv(15_000_001), without3dCsv = csv(8_500_001)))
        rejects(fit.copy(without3dCsv = csv(8_499_999)))
    }

    @Test
    fun scratchLibraryAddsFourMillionMeasuredBytes() {
        val extra = SizeEntry("base.apk", "classes2.dex", 4_000_000)
        val added = CostOwner(":app", "scratch")
        val scratch = fit.copy(
            baseCsv = csv(19_000_000), withMediaCsv = csv(21_000_000), without3dCsv = csv(12_500_000),
            entries = fit.entries + extra, expectedOwners = fit.expectedOwners + added,
            shares = shares + CostShare(extra, added, extra.bytes),
        )
        val failure = assertFailsWith<IllegalArgumentException> { scratch.sizeReport() }
        assertTrue(failure.message.orEmpty().contains("19000000 exceeds 15000000"))
    }

    @Test
    fun missingAmbiguousOrIncomparableMeasurementsFail() {
        for (bad in listOf("", "MIN\n7", "MAX", "MAX,MAX\n8,7", "MIN,MAX\n1", "MAX\n0", "MAX\n1\n15000000")) {
            rejects(fit.copy(baseCsv = bad))
        }
        rejects(fit.copy(abi = "armeabi-v7a"))
        rejects(fit.copy(withMediaCsv = ""))
        rejects(fit.copy(withMediaCsv = csv(14_000_000)))
        rejects(fit.copy(without3dCsv = csv(16_000_000)))
    }

    @Test
    fun incompleteDoubleOrUnknownAttributionFails() {
        rejects(fit.copy(expectedOwners = emptySet()))
        rejects(fit.copy(storeLibraries = setOf("store.a", "store.b", "unknown")))
        rejects(fit.copy(shares = shares.dropLast(1)))
        rejects(fit.copy(shares = shares + shares.last()))
        rejects(fit.copy(shares = shares.dropLast(1) + shares.last().copy(bytes = 129)))
        rejects(fit.copy(shares = shares.dropLast(1) + shares.last().copy(bytes = -1)))
        rejects(fit.copy(entries = fit.entries + dex))
        rejects(fit.copy(entries = fit.entries + dex.copy(name = "unattributed.dex")))
    }

    @Test
    fun firstScriptIsRequiredAndMediaMustStaySeparate() {
        rejects(fit.copy(firstScript = "other"))
        rejects(fit.copy(entries = listOf(dex), shares = shares.drop(1)))
        for (payload in listOf(script.copy(bytes = 60_001), script.copy(name = "assets/titles/test/image"))) {
            val changed = CostShare(payload, app, payload.bytes)
            rejects(fit.copy(entries = listOf(payload, dex), shares = shares.drop(1) + changed))
        }
        val media = script.copy(name = "assets/titles/test/extra")
        rejects(fit.copy(entries = fit.entries + media, shares = shares + CostShare(media, app, media.bytes)))
    }
}
