package studio.script.compiler

import java.nio.ByteBuffer
import java.security.MessageDigest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlin.test.assertTrue
import studio.kernel.AssetId
import studio.script.compiler.assets.ClipProvenance
import studio.script.compiler.assets.ClipSource
import studio.script.compiler.assets.IntakeMovie
import studio.script.compiler.delivery.ClipBytes
import studio.script.compiler.delivery.EpisodeClips
import studio.script.compiler.delivery.EpisodeVideos
import studio.script.compiler.delivery.VideoInput
import studio.script.compiler.delivery.planVideos
import studio.script.compiler.delivery.cutVideoUnits

class VideoUnitsTest {
    private val clip = ClipBytes(AssetId("a"), 10, 24)

    @Test fun requiredFilesAloneCarryTheSmallClip() {
        val cut = cutVideoUnits(2, "episode", listOf(clip))
        assertEquals("episode", cut.required.name)
        assertEquals(360, cut.required.shortSide)
        assertEquals(mapOf(clip.id to 10L), cut.required.files)
        val big = requireNotNull(cut.companion)
        assertEquals("video_2", big.name)
        assertEquals(540, big.shortSide)
        assertEquals(mapOf(clip.id to 24L), big.files)
    }

    @Test fun oneOptionalUnitForAllClipsAndNoneForAnEmptyEpisode() {
        val pair = cutVideoUnits(1, "install", listOf(clip, clip.copy(id = AssetId("b"))))
        assertEquals(2, pair.required.files.size)
        assertEquals(pair.required.files.keys, pair.companion?.files?.keys)
        assertNull(cutVideoUnits(1, "install", emptyList()).companion)
        assertFailsWith<IllegalArgumentException> { cutVideoUnits(1, "install", listOf(clip, clip)) }
        assertFailsWith<IllegalArgumentException> { cutVideoUnits(2, "video_2", listOf(clip)) }
    }

    private fun digest(bytes: ByteArray) = MessageDigest.getInstance("SHA-256").digest(bytes).toHexString()
    private fun header(side: Int): ByteArray {
        fun words(vararg n: Int) = ByteBuffer.allocate(n.size * 4).apply { n.forEach { putInt(it) } }.array()
        fun box(type: String, body: ByteArray) = words(body.size + 8) + type.toByteArray() + body
        val avc = ByteBuffer.allocate(78).putShort(24, 960).putShort(26, side.toShort()).array()
        val tables = box("stsd", words(0, 1) + box("avc1", avc)) + box("stts", words(0, 1, 1, 1)) +
            box("stsz", words(0, 1, 1)) + box("stss", words(0, 1, 1))
        val media = box("mdhd", words(0, 0, 0, 30, 1, 0)) + box("hdlr", words(0, 0, 0x76696465, 0, 0, 0)) +
            box("minf", box("stbl", tables))
        return box("moov", box("trak", box("mdia", media)))
    }

    private fun input(id: String, vararg sizes: Pair<Int, Int>): VideoInput {
        val headers = sizes.associate { (side, _) -> side to header(side) }
        val rows = sizes.associate { (side, size) ->
            val file = headers.getValue(side).copyOf(size)
            side to IntakeMovie(file, size.toLong(), digest(file), 960, side, "H.264", true, 1, 30, listOf(0))
        }
        return VideoInput(AssetId(id), headers, rows,
            ClipProvenance(ClipSource.FILMED, "fixture", "test-only", headers.mapValues { digest(it.value) }, false))
    }

    private fun episode(vararg clips: VideoInput) = EpisodeVideos("01", 2, "base", clips.toList())
    private fun declared(vararg ids: String) = listOf(EpisodeClips("01", 2, ids.map(::AssetId)))

    @Test fun sharedClipMustBeAvailableInEveryDeclaredEpisode() {
        val shared = input("shared", 360 to 512, 540 to 1024)
        val first = episode(shared).copy(episode = 1, requiredName = "first")
        val source = listOf(1, 2).map { EpisodeClips("01", it, listOf(AssetId("shared"))) }
        val omitted = listOf(first, episode())
        for (release in listOf(false, true)) {
            val plan = planVideos(omitted, null, release, source, null)
            assertEquals("ASSET_VIDEO_INVENTORY", plan.error)
            assertNull(plan.report)
            assertTrue(plan.units.isEmpty())
        }
        val complete = planVideos(listOf(episode(shared), first), null, true, source, null)
        assertEquals(listOf(1, 2), complete.units.map { it.episode })
        for (unit in complete.units) {
            assertEquals(512L, unit.required.files[shared.id])
            assertEquals(1024L, unit.companion?.files?.get(shared.id))
        }
        val empty = planVideos(omitted, null, true, listOf(source.first(), declared().single()), null)
        assertTrue(requireNotNull(empty.report).passed)
        assertTrue(empty.units.last().required.files.isEmpty())
        assertNull(empty.units.last().companion)
    }

    @Test fun inventoryMatchesExactIdentitiesBeforeCutting() {
        val movie = input("clip", 360 to 512, 540 to 1024)
        val row = declared("clip").single()
        val charged = listOf(episode(movie))
        val wrong = listOf(emptyList(), listOf(row.copy(season = "1")), declared("other"), declared("clip", "clip"))
        for (source in wrong) {
            assertEquals("ASSET_VIDEO_INVENTORY", planVideos(charged, null, true, source, null).error)
        }
        val duplicate = planVideos(charged + charged, null, true, listOf(row, row), null)
        assertEquals("ASSET_VIDEO_INVENTORY", duplicate.error)
        val missingFilm = planVideos(charged, null, true, listOf(row), AssetId("intro"))
        assertEquals("ASSET_VIDEO_INVENTORY", missingFilm.error)
        assertTrue(requireNotNull(planVideos(emptyList(), null, true, emptyList(), null).report).passed)
    }

    @Test fun acceptedWholeFilesSetBothCutsAndTheReleaseDecision() {
        val full = input("full", 360 to 8_000_001, 540 to 24_000_001)
        val episodes = listOf(episode(full))
        val dev = planVideos(episodes, null, false, declared("full"), null)
        val release = planVideos(episodes, null, true, declared("full"), null)
        val units = dev.units.single()
        assertEquals(8_000_001L, units.required.files[full.id])
        assertEquals(24_000_001L, units.companion?.files?.get(full.id))
        val report = requireNotNull(release.report)
        assertTrue(!report.passed && release.units.isEmpty())
        assertEquals(report.table, dev.report?.table)
        assertTrue("2 small 8000001 8000000 OVER full=8000001" in report.table)
        assertTrue("2 large 24000001 24000000 OVER full=24000001" in report.table)
    }

    @Test fun filmUsesOnlyItsOwnAccepted540File() {
        val movie = input("clip", 360 to 512, 540 to 1024)
        for (size in 12_000_000..12_000_001) {
            val plan = planVideos(listOf(episode(movie)), input("intro", 540 to size), true,
                declared("clip"), AssetId("intro"))
            val report = requireNotNull(plan.report)
            assertEquals(size == 12_000_000, report.passed)
            assertEquals(report.passed, plan.units.isNotEmpty())
            assertTrue("title film $size 12000000" in report.table)
            assertTrue("2 large 1024 24000000" in report.table)
        }
    }

    @Test fun missingOrAlteredFilesWithholdTheEntirePlanInBothModes() {
        val valid = input("ok", 360 to 512, 540 to 1024)
        val other = input("bad", 360 to 512, 540 to 1024)
        val row = other.accepted.getValue(540)
        val changed = row.file.copyOf().apply { this[lastIndex] = 1 }
        for ((rows, error) in listOf(
            (other.accepted - 540) to "ASSET_CLIP_SIZES",
            (other.accepted + (540 to row.copy(file = changed))) to "ASSET_CHECKSUM_MISMATCH",
            (other.accepted + (540 to row.copy(fileBytes = 512))) to "ASSET_CHECKSUM_MISMATCH",
            (other.accepted + (540 to row.copy(fps = 29))) to "ASSET_CLIP_RATE",
        )) {
            for (release in listOf(false, true)) {
                val episodes = listOf(episode(valid, other.copy(accepted = rows)))
                val plan = planVideos(episodes, null, release, declared("ok", "bad"), null)
                assertEquals(error, plan.error)
                assertNull(plan.report)
                assertTrue(plan.units.isEmpty())
            }
        }
    }

    @Test fun developmentWarningDoesNotAuthorizeRelease() {
        val movie = input("missing", 360 to 512, 540 to 1024).copy(provenance = null)
        val episodes = listOf(episode(movie))
        val dev = planVideos(episodes, null, false, declared("missing"), null)
        assertEquals(mapOf(movie.id to "ASSET_PROVENANCE_MISSING"), dev.warnings)
        assertEquals(512L, dev.units.single().required.files[movie.id])
        val release = planVideos(episodes, null, true, declared("missing"), null)
        assertEquals("ASSET_PROVENANCE_MISSING", release.error)
        assertNull(release.report)
        assertTrue(release.units.isEmpty())
    }
}
