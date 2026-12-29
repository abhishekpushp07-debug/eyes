package studio.media.audio

import studio.media.call.CallMix
import studio.media.tension.Band

internal enum class MixContext { CHAT, VOICE_NOTE, RECORDER, CALL, SCENE, STREAM, LOCK }

internal data class MixCell(
    val ambient: Float,
    val tension: Float,
    val cue: Float,
    val rampMs: Int,
) {
    /** Cue gain is a total budget. Divide by the enforced stream cap, including tones and loops. */
    fun busGain(bus: Bus, maxCueStreams: Int): Float {
        require(maxCueStreams > 0)
        return when (bus) {
            Bus.UI -> cue / maxCueStreams
            Bus.AMBIENT -> ambient
            Bus.TENSION -> tension
            Bus.CLIP -> UNITY
        }
    }
}

internal object MixTable {
    // Sample the speech policy once. Its duck is already included in the cell.
    private val duck = FocusPolicy().apply { speaking(true) }.plan(Bus.AMBIENT)
    private val levels = mapOf(
        MixContext.CHAT to MixCell(0.05f, 0.04f, 0.14f, duck.rampMs),
        MixContext.VOICE_NOTE to MixCell(0.04f, 0.02f, 0.10f, duck.rampMs),
        MixContext.RECORDER to MixCell(0.03f, 0.02f, 0.08f, duck.rampMs),
        MixContext.CALL to MixCell(0.04f, 0.02f, 0.12f, duck.rampMs),
        MixContext.SCENE to MixCell(0.06f, 0.04f, 0.10f, duck.rampMs),
        MixContext.STREAM to MixCell(0.05f, 0.03f, 0.10f, duck.rampMs),
        MixContext.LOCK to MixCell(0.02f, 0.01f, 0.15f, duck.rampMs),
    )

    fun cell(context: MixContext, band: Band, voiceSpeaking: Boolean): MixCell =
        cell(context, band, voiceSpeaking, UNITY)

    fun cell(context: MixContext, band: Band, voiceSpeaking: Boolean, titleScale: Float): MixCell {
        require(titleScale in 0.5f..UNITY)
        val base = levels.getValue(context)
        val bedScale = if (voiceSpeaking) titleScale * duck.gain else titleScale
        val tension = when (band) {
            Band.CALM -> SILENT
            Band.UNEASY -> 0.25f
            Band.ALERT -> 0.5f
            Band.PEAK -> UNITY
        }
        return MixCell(base.ambient * bedScale, base.tension * tension * bedScale, base.cue * titleScale, base.rampMs)
    }

    fun call(mix: CallMix, band: Band, titleScale: Float = UNITY): MixCell =
        cell(MixContext.CALL, band, mix.duckBed, titleScale)
}
