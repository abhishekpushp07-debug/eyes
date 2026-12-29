package studio.script.compiler

import org.junit.Assert.*
import org.junit.Test
import studio.script.compiler.delivery.*
import studio.script.compiler.report.MediaBudget
import java.nio.file.Files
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
        val first = Cut("first", listOf(1), true)
        assertEquals("DELIVERY_EPISODE_TWICE", errorOf(first, Cut("extra", listOf(1, 2), false)))
        assertEquals("DELIVERY_FIRST_NOT_INSTALLED", errorOf(first.copy(base = false)))
        assertEquals("DELIVERY_COVERAGE", errorOf(first))
        assertEquals("DELIVERY_UNIT_ID", errorOf(first.copy(id = "../outside")))
    }

    @Test fun declarationsMatchMeasuredOutputAndRejectReservedNamesAcrossTitles() {
        val cuts = listOf(Cut("both", listOf(2, 1), true))
        val declared = listOf(Declaration("demo", 2), Declaration("other", 2, cuts))
        val expected = deliveryPlan(declared).flatten()
        val actual = deliveryUnits(listOf(sample, sample.copy(prefix = "other", cuts = cuts))).getOrThrow()
        assertEquals(expected, actual.map { it.cut })
        for (name in listOf("base", "demo_e2")) {
            val bad = Declaration("other", 2, listOf(cuts.single().copy(id = name)))
            val error = assertThrows(IllegalArgumentException::class.java) { deliveryPlan(declared.take(1) + bad) }
            assertEquals("DELIVERY_UNIT_ID", error.message)
        }
    }

    @Test fun writeCompleteFreshTreesAndLeaveEarlierOutputIntactOnRejection() {
        val parent = Files.createTempDirectory("units-")
        try {
            val (root, cuts) = writeDeliveryUnits(listOf(sample), parent)
            for (folder in deliveryUnits(listOf(sample)).getOrThrow()) {
                assertTrue(folder.cut in cuts)
                for ((path, data) in folder.files) {
                    assertArrayEquals(data, Files.readAllBytes(root.resolve("${folder.cut.id}/$path")))
                }
            }
            val (next, _) = writeDeliveryUnits(listOf(sample.copy(prefix = "new")), parent)
            assertFalse(Files.exists(next.resolve("demo_e2")))
            media[0] = 1
            assertThrows(IllegalArgumentException::class.java) { writeDeliveryUnits(listOf(sample), parent) }
            assertArrayEquals(byteArrayOf(7, 9), Files.readAllBytes(root.resolve("demo_e2/media/demo.bin")))
        } finally {
            parent.toFile().deleteRecursively()
        }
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
        // Eight valid episodes fill the entire unit before its manifest.
        val episodes = (1..8).toList()
        val data = ByteArray(7_499_999)
        val asset = file.copy(size = data.size.toLong(), sha256 = hash(data))
        val rows = episodes.associateWith { listOf(asset.copy(path = "demo$it.bin")) }
        val big = sample.copy(packs = episodes.associateWith { byteArrayOf(1) },
            budget = MediaBudget(rows), media = episodes.associate { "demo$it.bin" to data },
            cuts = listOf(Cut("full", episodes, true)))
        assertEquals("DELIVERY_UNIT_SIZE", deliveryUnits(listOf(big)).exceptionOrNull()?.message)
    }

    @Test fun compressedLimitAppliesToEveryPackInDefaultAndCombinedCuts() {
        for (cuts in listOf(null, listOf(Cut("both", listOf(1, 2), true)))) {
            for (number in 1..2) {
                fun build(size: Int) = deliveryUnits(listOf(sample.copy(
                    packs = sample.packs + (number to ByteArray(size)), cuts = cuts)))
                for (size in listOf(1, 60_000)) {
                    val path = "packs/e$number.pack"
                    assertEquals(size, build(size).getOrThrow().single { path in it.files }.files.getValue(path).size)
                }
                for (size in listOf(0, 60_001)) {
                    assertEquals("DELIVERY_PACK_SIZE", build(size).exceptionOrNull()?.message)
                }
            }
        }
    }

    @Test fun manifestRowsMustFitTheVerifierIncludingPathSizeAndDigest() {
        fun build(n: Int): Result<List<Folder>> {
            val path = "a".repeat(n) + ".bin"
            return deliveryUnits(listOf(sample.copy(
                budget = MediaBudget(mapOf(1 to listOf(file.copy(path = path)), 2 to emptyList())),
                media = mapOf(path to media))))
        }
        val count = 4096 - "media/.bin\t2\t".length - 64
        val folder = build(count).getOrThrow().first()
        val row = folder.files.getValue("manifest.tsv").decodeToString().lineSequence().first()
        assertEquals(4096, row.length)
        assertEquals("DELIVERY_MANIFEST_ROW", build(count + 1).exceptionOrNull()?.message)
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
