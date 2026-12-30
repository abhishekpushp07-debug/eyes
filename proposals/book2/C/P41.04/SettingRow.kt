package studio.ui.hub.settings

import studio.ui.kit.type.Block

interface ReadingPreview {
    val block: Block
    val gapMs: Long
    val solid: Boolean
    val spoken: String
}

data class SettingsSample(
    val fontScale: Float,
    val bold: Boolean,
    val contrast: Boolean,
    val captions: Boolean,
    val reducedMotion: Boolean,
    val twoPress: Boolean
)

/** Bind a fallible writer explicitly so an ordinary tap and a reader use the same edit. */
fun interface SettingAction : () -> Unit {
    fun perform(): Boolean
    override fun invoke() { perform() }
}

data class SettingRow(
    val label: String,
    val effect: String,
    val value: String,
    val source: String? = null,
    val sample: SettingsSample? = null,
    val preview: ReadingPreview? = null,
    /** Stable owner token for one control across redraws, compared by identity. */
    val editKey: Any? = null,
    val activate: () -> Unit
) {
    init { require(label.isNotBlank() && effect.isNotBlank() && value.isNotBlank()) }
    val spoken = buildString {
        for (part in listOfNotNull(label, effect, value, source)) {
            if (isNotEmpty()) append(if (last() in ".!?…।。") " " else ". ")
            append(part)
        }
    }
}
