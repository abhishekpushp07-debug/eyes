package studio.script.model

import studio.kernel.ContactId
import studio.kernel.SeasonId
import studio.kernel.StoryDate
import studio.kernel.TitleId
import studio.script.model.ir.AssetRef
import studio.script.model.ir.Body
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.PackHeader
import studio.script.model.ir.PictureMetadata
import studio.script.model.ir.VoicePeaks
import studio.script.model.pack.PackCodec
import studio.script.model.pack.PackExpectation
import studio.script.model.pack.PackReader
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

@Suppress("MagicNumber") // One-second voice attachment and malformed envelopes.
internal class VoiceMetadataTest {
    private val header = PackHeader(TitleId("sample"), SeasonId("s1"), 1, "Open", StoryDate(2028, 1, 1), "Test")
    private val sender = ContactId("sender")
    private val cast = Cast(listOf(Contact(sender, "Sender")))
    private val expect = PackExpectation(header.title, header.season, 1, cast)
    private val op = Op.Say(sender, Body.Media("voice", seconds = 1))
    private val pack = EpisodePack(header, listOf(Op.Enter(OpContext.InScene), op, Op.Lock("End", true)))
    private val ref = AssetRef("sample", "voice", false, hash = "present", op = 1)

    @Test
    fun frozenEnvelopeSurvivesReleasePackWithoutChangingLegacyVoice() {
        val bins = MutableList(64) { it }
        val waveform = VoicePeaks(1000L, bins)
        bins.clear()
        assertEquals(ref, read(ref))
        val result = assertNotNull(read(ref.copy(waveform = waveform))?.waveform)
        assertEquals(1000L, result.durationMs)
        assertEquals(List(64) { it }, result.peaks)
    }

    @Test
    fun enforcesRangeLengthDurationAndBinding() {
        val bad =
            listOf(
                VoicePeaks(1000L, listOf(4)),
                VoicePeaks(1000L, List(64) { 256 }),
                VoicePeaks(1000L, List(64) { -1 }),
                VoicePeaks(0L, List(64) { 64 }),
            )
        for (metadata in bad) assertNull(read(ref.copy(waveform = metadata)))
        val voice = ref.copy(waveform = VoicePeaks(1000L, List(64) { 123 }))
        assertNull(read(voice.copy(kind = "image")))
        assertNull(read(voice.copy(op = 0)))
        assertNull(read(voice.copy(placeholder = true, hash = null), release = false))
        assertNull(read(voice.copy(picture = PictureMetadata("Shape", emptyList()))))
    }

    private fun read(
        asset: AssetRef,
        release: Boolean = true,
    ): AssetRef? {
        val bytes = PackCodec.V1.encode(pack.withAssets(release, listOf(asset)))
        return PackReader
            .read(bytes, expect.copy(release = release))
            .getOrNull()
            ?.header
            ?.assetRefs
            ?.single()
    }
}
