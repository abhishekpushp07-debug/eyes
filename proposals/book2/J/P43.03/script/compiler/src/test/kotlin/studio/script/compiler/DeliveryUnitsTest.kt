package studio.script.compiler

import org.junit.Assert.*
import org.junit.Test
import studio.script.compiler.delivery.*
import studio.script.compiler.report.MediaBudget
import java.security.MessageDigest

class DeliveryUnitsTest {
    private val media = byteArrayOf(7, 9)
    private fun hash(data: ByteArray) = MessageDigest.getInstance("SHA-256").digest(data).toHexString()
    private val file = MediaBudget.Asset("demo.bin", "model", 2, hash(media))
    private val sample = Season("demo", mapOf(2 to byteArrayOf(2), 1 to byteArrayOf(1)),
        MediaBudget(mapOf(2 to listOf(file), 1 to listOf(file))), mapOf(file.path to media))
    private fun errorOf(vararg cuts: Cut) =
        deliveryUnits(listOf(sample.copy(cuts = cuts.toList()))).exceptionOrNull()?.message

    @Test fun defaultCutIsOrderedAndOnlyFirstIsBase() {
        val folders = deliveryUnits(listOf(sample)).getOrThrow()
        assertEquals(listOf(Cut("demo_e1", listOf(1), true), Cut("demo_e2", listOf(2), false)), folders.map { it.cut })
    }

    @Test fun duplicateMissingAndOnDemandFirstAreRejected() {
        val first = Cut("base", listOf(1), true)
        assertEquals("DELIVERY_EPISODE_TWICE", errorOf(first, Cut("extra", listOf(1, 2), false)))
        assertEquals("DELIVERY_FIRST_NOT_INSTALLED", errorOf(first.copy(base = false)))
        assertEquals("DELIVERY_COVERAGE", errorOf(first))
        assertEquals("DELIVERY_UNIT_ID", errorOf(first.copy(id = "../outside")))
    }

    @Test fun sharedFileOnceAndCompleteManifest() {
        val combined = sample.copy(cuts = listOf(Cut("both", listOf(1, 2), true)))
        val folder = deliveryUnits(listOf(combined)).getOrThrow().single()
        media[0] = 1
        assertEquals(4, folder.files.size)
        assertEquals(folder.files.values.sumOf { it.size.toLong() }, folder.bytes)
        val rows = folder.files.getValue("manifest.tsv").decodeToString().trimEnd().lines()
        assertEquals(listOf("media/demo.bin\t2\t${file.sha256}", "packs/e1.pack\t1\t${hash(byteArrayOf(1))}",
            "packs/e2.pack\t1\t${hash(byteArrayOf(2))}"), rows)
        assertEquals("DELIVERY_CHANGED", deliveryUnits(listOf(combined)).exceptionOrNull()?.message)
    }

    @Test fun countAndIdentityAreBuildWide() {
        val build = List(50) { sample.copy(prefix = "demo$it") }
        assertEquals(100, deliveryUnits(build).getOrThrow().size)
        assertEquals("DELIVERY_UNIT_COUNT", deliveryUnits(build + sample).exceptionOrNull()?.message)
        assertEquals("DELIVERY_UNIT_ID", deliveryUnits(build + build.first()).exceptionOrNull()?.message)
    }

    @Test fun capIncludesOtherFilesAndManifest() {
        val big = sample.copy(packs = mapOf(1 to ByteArray(59_999_998), 2 to byteArrayOf(2)))
        assertEquals("DELIVERY_UNIT_SIZE", deliveryUnits(listOf(big)).exceptionOrNull()?.message)
    }

    @Test fun noSilentAliasLossOrLaterCutMutation() {
        val numbers = mutableListOf(1, 2)
        val combined = sample.copy(cuts = listOf(Cut("both", numbers, true)))
        val folder = deliveryUnits(listOf(combined)).getOrThrow().single()
        numbers.clear()
        assertEquals(listOf(1, 2), folder.cut.episodes)
        val alias = sample.copy(media = sample.media + ("duplicate.bin" to media))
        assertEquals("DELIVERY_MEDIA_COVERAGE", deliveryUnits(listOf(alias)).exceptionOrNull()?.message)
    }

    @Test fun rejectGapsAndInvalidDeepPaths() {
        val gap = sample.copy(packs = mapOf(2 to byteArrayOf(2)), budget = MediaBudget(mapOf(2 to listOf(file))))
        assertEquals("DELIVERY_COVERAGE", deliveryUnits(listOf(gap)).exceptionOrNull()?.message)
        val bad = file.copy(path = "x/".repeat(10000) + ".hidden")
        val invalid = sample.copy(budget = MediaBudget(mapOf(1 to listOf(bad), 2 to emptyList())),
            media = mapOf(bad.path to media))
        assertEquals("DELIVERY_ASSET_PATH", deliveryUnits(listOf(invalid)).exceptionOrNull()?.message)
    }
}
