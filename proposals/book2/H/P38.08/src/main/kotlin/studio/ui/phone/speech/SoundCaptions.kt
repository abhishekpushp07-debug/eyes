package studio.ui.phone.speech

import studio.platform.a11y.CaptionPreference

internal class SoundCaptions(private val preference: CaptionPreference) {
    enum class Setting { SYSTEM, ON, OFF }
    enum class Surface { VOICE_NOTE, RECORDING, CALL, SCENE, STREAM }
    enum class Slot { TRANSCRIPT_TOP, CAPTION_LIST, BELOW_STREAM }

    data class SecondaryLine(val slot: Slot, val text: String) {
        fun insertInto(rows: MutableList<String>) {
            if (slot == Slot.TRANSCRIPT_TOP) rows.add(0, text) else rows.add(text)
        }
    }

    fun visible(mediaVolume: Int, setting: Setting = Setting.SYSTEM): Boolean =
        mediaVolume == 0 || when (setting) {
            Setting.SYSTEM -> preference.enabled()
            Setting.ON -> true
            Setting.OFF -> false
        }

    private var lastStart: Long? = null

    // One UI-thread sequence of sound starts. Recomposition and old callbacks retain their original ID.
    fun start(
        occurrence: Long,
        surface: Surface,
        heard: String?,
        mediaVolume: Int,
        setting: Setting = Setting.SYSTEM,
    ): SecondaryLine? {
        if (lastStart?.let { occurrence <= it } == true) return null
        lastStart = occurrence
        val text = bracket(heard) ?: return null
        if (!visible(mediaVolume, setting)) return null
        val slot = when (surface) {
            Surface.VOICE_NOTE -> Slot.TRANSCRIPT_TOP
            Surface.RECORDING, Surface.CALL, Surface.SCENE -> Slot.CAPTION_LIST
            Surface.STREAM -> Slot.BELOW_STREAM
        }
        return SecondaryLine(slot, text)
    }

    companion object {
        // Only the published heard decision is eligible. Preserve the writer's text verbatim.
        fun bracket(heard: String?): String? =
            heard?.takeUnless { it.isBlank() || it == "atmosphere" }?.let { "[$it]" }
    }
}
