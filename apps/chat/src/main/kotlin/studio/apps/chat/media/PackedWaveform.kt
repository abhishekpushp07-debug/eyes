package studio.apps.chat.media

import studio.script.model.ir.AssetRef

/** The caller supplies the revealed operation's voice reference, never a path to the audio stream. */
internal fun AssetRef.voiceBars(statedMs: Long): List<Float> {
    val samples = waveform?.takeIf { kind == "voice" && !placeholder && it.valid() }
    return VoiceWaveform.bars(id, statedMs, samples?.peaks)
}
