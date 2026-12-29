package studio.script.compiler

import java.nio.ByteBuffer
import java.security.MessageDigest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import studio.script.compiler.assets.*

class ClipFactsTest {
    private fun words(vararg n: Int) = ByteBuffer.allocate(n.size * 4).apply { n.forEach { putInt(it) } }.array()
    private fun box(type: String, body: ByteArray) = words(body.size + 8) + type.toByteArray() + body

    private fun header(
        side: Int,
        frames: Int = 60,
        fps: Int = 30,
        sync: List<Int> = (1..frames step maxOf(1, fps / 2)).toList(),
        timing: ByteArray = words(1, frames, 10),
        codec: String = "avc1",
        ticks: Int = frames * 10,
    ): ByteArray {
        val mdhd = box("mdhd", words(0, 0, 0, fps * 10, ticks, 0))
        val hdlr = box("hdlr", words(0, 0) + "vide".toByteArray() + words(0, 0, 0))
        val entry = ByteBuffer.allocate(78).putShort(24, 960).putShort(26, side.toShort()).array()
        val tables = box("stsd", words(0, 1) + box(codec, entry)) +
            box("stts", words(0) + timing) + box("stsz", words(0, 1, frames)) +
            box("stss", words(0, sync.size, *sync.toIntArray()))
        val media = box("mdia", mdhd + hdlr + box("minf", box("stbl", tables)))
        return box("moov", box("trak", media))
    }

    private val pair = mapOf(540 to header(540), 360 to header(360))
    private val sidecar = ClipProvenance(
        ClipSource.GENERATED, "fixture", "test-only",
        pair.mapValues { MessageDigest.getInstance("SHA-256").digest(it.value).toHexString() },
        recognisable = false, tool = "fixture", model = "dummy", nobodyReal = true,
    )

    private fun film(header: ByteArray) = checkClip(ClipKind.FILM, mapOf(540 to header), null, false)
    private fun clip(record: ClipProvenance?) = checkClip(ClipKind.CLIP, pair, record, true)

    @Test fun reportsBothSyntheticHeaders() {
        val result = clip(sidecar)
        assertEquals(null, result.error)
        for ((side, bytes) in pair) {
            val facts = result.facts.getValue(side)
            assertEquals(ClipFacts(960, side, bytes.size, "H.264", 60, 30, 15), facts)
            assertEquals(2000L, facts.durationMs)
        }
    }

    @Test fun twoSecondGapOverridesStaleSidecar() {
        val headers = pair + (360 to header(360, 61, sync = listOf(1, 61)))
        assertEquals("ASSET_CLIP_KEYFRAMES", checkClip(ClipKind.CLIP, headers, sidecar, true).error)
    }

    @Test fun oneFrameOrRateDifferenceRefused() {
        for (bytes in listOf(header(360, 59), header(360, fps = 25))) {
            val check = checkClip(ClipKind.CLIP, pair + (360 to bytes), sidecar, true)
            assertEquals("ASSET_CLIP_SIZES_DISAGREE", check.error)
            assertTrue(check.facts.isEmpty())
        }
    }

    @Test fun oddRateAndFinalDisplayedFrame() {
        assertEquals(12, film(header(540, 25, 25, listOf(1, 13))).facts.getValue(540).maxGapFrames)
        for (keys in listOf(emptyList(), listOf(2), listOf(1, 14), listOf(1, 12), listOf(1, 13, 13),
            listOf(1, 13, 12), listOf(1, 13, 26))) {
            assertEquals("ASSET_CLIP_KEYFRAMES", film(header(540, 25, 25, keys)).error)
        }
    }

    @Test fun constantRateAndDurationFromTables() {
        assertEquals(null, film(header(540, timing = words(2, 15, 10, 45, 10))).error)
        assertEquals("ASSET_CLIP_RATE", film(header(540, timing = words(2, 15, 10, 45, 11))).error)
        assertEquals("ASSET_CLIP_RATE", film(header(540, timing = words(1, 60, 0))).error)
        assertEquals("ASSET_CLIP_DURATION", film(header(540, timing = words(1, 61, 10))).error)
        assertEquals("ASSET_CLIP_DURATION", film(header(540, ticks = 599)).error)
        assertEquals("ASSET_CLIP_DURATION", film(header(540, timing = words(1, Int.MAX_VALUE, 10))).error)
    }

    @Test fun exactLengthsAndSets() {
        for (kind in ClipKind.entries) {
            for (over in 0..1) {
                val inputs = kind.sides.associateWith { header(it, kind.seconds * 30 + over) }
                val result = checkClip(kind, inputs, null, false)
                assertEquals(if (over == 0) null else "ASSET_CLIP_DURATION", result.error)
            }
        }
        assertEquals("ASSET_CLIP_SIZES", checkClip(ClipKind.FILM, pair, null, false).error)
        assertEquals("ASSET_CLIP_SIZES", checkClip(ClipKind.CLIP, pair - 360, null, false).error)
        assertEquals("ASSET_CLIP_SIZE", film(header(360)).error)
        assertEquals("ASSET_CLIP_HEADER", film(header(540, codec = "bad!")).error)
    }

    @Test fun malformedBoundsFailClosed() {
        val good = header(540)
        for (n in good.indices) assertEquals("ASSET_CLIP_HEADER", film(good.copyOf(n)).error)
        for (size in listOf(-1, 0, 1, 7, Int.MAX_VALUE)) {
            assertEquals("ASSET_CLIP_HEADER", film(ByteBuffer.wrap(good.copyOf()).putInt(8, size).array()).error)
        }
        assertEquals("ASSET_CLIP_HEADER", film(good + good).error)
        assertEquals("ASSET_CLIP_HEADER", film(ByteArray(2_000_001)).error)
    }

    @Test fun missingAndChangedRecords() {
        assertEquals("ASSET_PROVENANCE_MISSING", checkClip(ClipKind.CLIP, pair, null, false).warning)
        assertEquals("ASSET_PROVENANCE_MISSING", clip(null).error)
        val changed = pair + (540 to header(540, timing = words(2, 15, 10, 45, 10)))
        assertEquals("ASSET_CHECKSUM_MISMATCH", checkClip(ClipKind.CLIP, changed, sidecar, true).error)
        assertEquals("ASSET_CHECKSUM_MISMATCH", clip(sidecar.copy(headerSha256 = emptyMap())).error)
    }

    @Test fun recognisableFixtureRequiresConsent() {
        val record = ClipProvenance(ClipSource.FILMED, "fixture", "test-only", sidecar.headerSha256, true)
        assertEquals("CLIP_CONSENT_MISSING", clip(record).error)
        assertEquals("CLIP_CONSENT_MISSING", clip(record.copy(consentRef = " ")).error)
        assertEquals(null, clip(record.copy(consentRef = "dummy-ref")).error)
    }

    @Test fun generatedDeclarationsAndRedaction() {
        for (bad in listOf(sidecar.copy(tool = " "), sidecar.copy(model = null),
            sidecar.copy(nobodyReal = false), sidecar.copy(consentRef = "dummy-ref"))) {
            assertEquals("CLIP_GENERATED_INVALID", clip(bad).error)
        }
        assertEquals("ASSET_PROVENANCE_INVALID", clip(sidecar.copy(maker = "")).error)
        assertEquals("ASSET_PROVENANCE_INVALID", clip(sidecar.copy(licence = " ")).error)
        assertEquals(clip(sidecar), clip(sidecar.copy(maker = "other", model = "alternate")))
    }
}
