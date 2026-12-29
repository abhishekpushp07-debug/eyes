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

data class SettingRow(
    val label: String,
    val effect: String,
    val value: String,
    val source: String? = null,
    val sample: SettingsSample? = null,
    val preview: ReadingPreview? = null,
    val activate: () -> Unit
) {
    init { require(label.isNotBlank() && effect.isNotBlank() && value.isNotBlank()) }
    val spoken = listOfNotNull(label, effect, value, source).joinToString(". ")
}
