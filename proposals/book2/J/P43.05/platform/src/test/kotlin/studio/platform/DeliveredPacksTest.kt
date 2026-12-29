package studio.platform

import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import studio.platform.packs.*
import java.nio.file.Files
import java.security.MessageDigest

class DeliveredPacksTest {
    @get:Rule val disk = TemporaryFolder()
    private val store get() = disk.root.toPath().resolve("store")
    private val retained get() = disk.root.toPath().resolve("private")
    private val edition = Edition("a", 2, Origin.Delivered)
    private val data = sortedMapOf("packs/e2.pack" to "AB", "packs/e3.pack" to "CD", "media/a.ogg" to "EF")
    private fun hash(s: String) = MessageDigest.getInstance("SHA-256").digest(s.encodeToByteArray()).toHexString()
    private fun source(id: Edition = edition) = DeliveredPacks(
        store, retained, id, "s1", "u2",
        data.mapValues { (_, text) -> FileStamp(text.length.toLong(), hash(text)) },
    )

    private fun stage(n: Long = 1): String {
        val root = store.resolve(n.toString())
        val manifest = buildString {
            for ((name, text) in data) {
                val path = root.resolve(name)
                Files.createDirectories(path.parent)
                Files.writeString(path, text)
                appendLine("$name\t${text.length}\t${hash(text)}")
            }
        }
        Files.writeString(root.resolve("manifest.tsv"), manifest)
        return hash(manifest)
    }

    @Test fun verificationPrecedesListingAndTheCopiesSurviveRemoval() {
        val expected = stage()
        assertNull(source().installed(1))
        assertFalse(source().install(1) { _, _ -> false })
        assertNull(source().history(2))
        assertTrue(source().install(1) { root, hash -> root == store.resolve("1") && hash == expected })
        assertEquals(edition, source().installed(1))
        assertTrue(store.toFile().deleteRecursively())
        assertNull(source().installed(1))
        assertEquals("AB", source().history(2)?.decodeToString())
        assertEquals("CD", source().history(3)?.decodeToString())
        assertNull(source().history(4))
    }

    @Test fun sameVersionAndSameBytesStillNeedANewReceipt() {
        stage()
        assertTrue(source().install(1) { _, _ -> true })
        stage(2)
        assertNull(source().installed(2))
        assertFalse(source().install(2) { _, _ -> false })
        assertEquals("AB", source().history(2)?.decodeToString())
        assertTrue(source().install(2) { _, _ -> true })
        assertNull(source().installed(1))
        assertEquals(edition, source().installed(2))
        data["media/a.ogg"] = "XX"
        stage(3)
        assertNull(source().installed(2))
        assertNull(source().installed(3))
    }

    @Test fun editionIdentityIsPartOfTheMarker() {
        stage()
        assertTrue(source().install(1) { _, _ -> true })
        for (other in listOf(edition.copy(version = 3), edition.copy(title = "b"))) {
            assertNull(source(other).installed(1))
            assertNull(source(other).history(2))
        }
    }

    @Test fun partialCopyAndMissingMediaCannotPublish() {
        stage()
        Files.writeString(store.resolve("1/packs/e3.pack"), "XX")
        assertFalse(source().install(1) { _, _ -> true })
        assertNull(source().history(2))
        assertNull(source().installed(1))
        stage(2)
        assertTrue(source().install(2) { _, _ -> true })
        Files.delete(store.resolve("2/media/a.ogg"))
        assertNull(source().installed(2))
        assertEquals("AB", source().history(2)?.decodeToString())
    }

    @Test fun corruptedCopyDoesNotReadOrList() {
        stage()
        assertTrue(source().install(1) { _, _ -> true })
        val folder = retained.toFile().listFiles()!!.single()
        folder.resolve("e2.pack").writeText("XX")
        assertNull(source().installed(1))
        assertNull(source().history(2))
    }

    @Test fun wholeEditionWinsAcrossThreeLocations() {
        val local = edition.copy(origin = Origin.Local)
        val base = edition.copy(origin = Origin.Base)
        for (best in listOf(edition, local, base)) {
            val newer = best.copy(version = 3)
            val other = newer.copy(title = "b", version = 9)
            assertEquals(newer, selectEdition("a", listOf(other, local, edition, base, newer)))
        }
        assertEquals(local, selectEdition("a", listOf(base, edition, local)))
        assertEquals(edition, selectEdition("a", listOf(base, edition)))
        assertNull(selectEdition("b", listOf(edition)))
    }

    @Test fun failedRecheckRevokesPlayButKeepsTheVerifiedCopy() {
        stage()
        assertTrue(source().install(1) { _, _ -> true })
        Files.writeString(store.resolve("1/media/a.ogg"), "XX")
        assertFalse(source().install(1) { _, _ -> false })
        assertNull(source().installed(1))
        assertEquals("AB", source().history(2)?.decodeToString())
        stage(2)
        assertTrue(source().install(2) { _, _ -> true })
        assertFalse(source().install(1) { _, _ -> true })
        assertEquals(edition, source().installed(2))
    }

    @Test fun compressedEpisodePackBudgetIsIndependentOfUnitBudget() {
        data["packs/e2.pack"] = "x".repeat(60_000)
        stage()
        assertTrue(source().install(1) { _, _ -> true })
        assertEquals(60_000, source().history(2)?.size)
        data["packs/e2.pack"] = "x".repeat(60_001)
        assertThrows(IllegalArgumentException::class.java) { source() }
        val hash = hash("x")
        assertThrows(IllegalArgumentException::class.java) {
            DeliveredPacks(
                store, retained, edition, "s1", "u2",
                mapOf("packs/e2.pack" to FileStamp(1, hash), "media/a.ogg" to FileStamp(59_999_999, hash)),
            )
        }
    }

    @Test fun firstFailedAttemptReservesGenerationWithoutExposingPartialHistory() {
        stage(1)
        stage(Long.MAX_VALUE)
        val bad = store.resolve("${Long.MAX_VALUE}/packs/e3.pack")
        Files.writeString(bad, "XX")
        assertFalse(source().install(Long.MAX_VALUE) { _, _ -> true })
        assertNull(source().history(2))
        assertFalse(source().install(1) { _, _ -> error("stale verification") })
        assertNull(source().history(2))
        stage(Long.MAX_VALUE)
        assertTrue(source().install(Long.MAX_VALUE) { _, _ -> true })
        assertEquals(edition, source().installed(Long.MAX_VALUE))
    }

    @Test fun changedLegacyOrMissingMarkerCannotPromoteAnotherGeneration() {
        stage()
        stage(2)
        assertTrue(source().install(1) { _, _ -> true })
        val marker = retained.toFile().listFiles()!!.single().resolve("verified")
        val original = marker.readText()
        for (bad in listOf(original.replaceFirst("1", "2"), "2", "-2", "", null)) {
            if (bad == null) assertTrue(marker.delete()) else marker.writeText(bad)
            assertNull(source().installed(2))
            assertNull(source().history(2))
            assertFalse(source().install(2) { _, _ -> error("untrusted floor") })
        }
    }

    @Test fun recheckStateAndEditionAreBoundToTheReceipt() {
        stage()
        assertTrue(source().install(1) { _, _ -> true })
        val marker = retained.toFile().listFiles()!!.single().resolve("verified")
        val ready = marker.readText()
        assertFalse(source().install(1) { _, _ -> false })
        assertEquals("AB", source().history(2)?.decodeToString())
        val journal = marker.parentFile.resolve("checking")
        assertFalse(marker.exists())
        marker.writeText(journal.readText().replace("History", "Ready"))
        assertNull(source().installed(1))
        assertFalse(source().install(1) { _, _ -> error("conflicting receipts") })
        assertTrue(journal.delete())
        assertNull(source().installed(1))
        val other = source(edition.copy(version = 3))
        assertFalse(other.install(1) { _, _ -> false })
        val foreign = retained.toFile().listFiles()!!.single { it != marker.parentFile }.resolve("verified")
        assertTrue(foreign.parentFile.resolve("checking").delete())
        foreign.writeText(ready)
        assertNull(other.installed(1))
        assertNull(other.history(2))
    }

    @Test fun interruptedFirstCheckAndRecheckLeaveNoMarkerAndPermitFreshVerification() {
        stage()
        for (first in listOf(true, false)) {
            assertThrows(IllegalStateException::class.java) {
                source().install(1) { _, _ ->
                    check(!retained.toFile().listFiles()!!.single().resolve("verified").exists())
                    error("interrupted")
                }
            }
            val folder = retained.toFile().listFiles()!!.single()
            assertFalse(folder.resolve("verified").exists())
            assertTrue(folder.resolve("checking").isFile)
            assertNull(source().installed(1))
            assertEquals(if (first) null else "AB", source().history(2)?.decodeToString())
            assertTrue(source().install(1) { _, _ -> true })
            assertFalse(folder.resolve("checking").exists())
            assertTrue(folder.resolve("verified").isFile)
            assertEquals(edition, source().installed(1))
        }
    }

    @Test fun interruptedWithdrawalReservesTheNewFloorAndKeepsOldHistory() {
        stage()
        stage(2)
        assertTrue(source().install(1) { _, _ -> true })
        val folder = retained.toFile().listFiles()!!.single()
        val marker = folder.resolve("verified")
        val old = marker.readBytes()
        assertFalse(source().install(2) { _, _ -> false })
        marker.writeBytes(old) // Interrupted after publishing History, before withdrawing Ready.
        assertNull(source().installed(1))
        assertNull(source().installed(2))
        assertNull(source().history(2))
        assertFalse(source().install(1) { _, _ -> error("stale generation") })
        assertArrayEquals(old, marker.readBytes())
        var checks = 0
        assertFalse(source().install(2) { _, _ ->
            checks++
            assertFalse(marker.exists())
            false
        })
        assertEquals(1, checks)
        assertNull(source().installed(2))
        assertEquals("AB", source().history(2)?.decodeToString())
        assertTrue(source().install(2) { _, _ -> true })
        assertEquals(edition, source().installed(2))
    }

    @Test fun interruptedPublicationRequiresAnotherCompleteVerification() {
        stage()
        for (first in listOf(true, false)) {
            assertFalse(source().install(1) { _, _ -> false })
            val folder = retained.toFile().listFiles()!!.single()
            val journal = folder.resolve("checking")
            val pending = journal.readBytes()
            assertTrue(source().install(1) { _, _ -> true })
            journal.writeBytes(pending) // Interrupted before clearing Pending or History.
            assertNull(source().installed(1))
            assertNull(source().history(2))
            assertThrows(IllegalStateException::class.java) {
                source().install(1) { _, _ ->
                    check(!folder.resolve("verified").exists())
                    error("interrupted again")
                }
            }
            assertFalse(folder.resolve("verified").exists())
            assertNull(source().installed(1))
            assertEquals(if (first) null else "AB", source().history(2)?.decodeToString())
            assertTrue(source().install(1) { _, _ -> true })
            assertFalse(journal.exists())
            assertEquals(edition, source().installed(1))
        }
    }

    @Test fun impossiblePairsStayUntouchedEvenWithANewerGeneration() {
        for (n in 1L..3L) stage(n)
        assertFalse(source().install(2) { _, _ -> false })
        val folder = retained.toFile().listFiles()!!.single()
        val marker = folder.resolve("verified")
        val journal = folder.resolve("checking")
        val pending2 = journal.readBytes()
        assertTrue(source().install(2) { _, _ -> true })
        val ready2 = marker.readBytes()
        assertFalse(source().install(2) { _, _ -> false })
        val history2 = journal.readBytes()
        assertTrue(source().install(3) { _, _ -> true })
        val ready3 = marker.readBytes()
        assertTrue(folder.deleteRecursively())
        assertTrue(source().install(1) { _, _ -> true })
        val ready1 = marker.readBytes()
        for ((before, after) in listOf(pending2 to ready3, pending2 to ready1, history2 to ready3,
            pending2.copyOf(5) to ready2, history2 to ready1.copyOf(5))) {
            journal.writeBytes(before)
            marker.writeBytes(after)
            assertFalse(source().install(3) { _, _ -> error("invalid pair") })
            assertArrayEquals(before, journal.readBytes())
            assertArrayEquals(after, marker.readBytes())
            assertNull(source().installed(3))
            assertNull(source().history(2))
        }
    }
}
