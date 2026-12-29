package studio.ui.hub.settings

import studio.platform.settings.*
import studio.ui.kit.type.Block
import studio.ui.kit.type.ScaledType

/** Apply edits through the existing settings owner. One snapshot serves all reading surfaces. */
data class ReadingComfort(
    val spacing: Spacing = Spacing.Standard,
    val plain: Boolean = false,
    val alwaysTime: Boolean = false,
    val pace: Pace = Pace.Normal,
) {
    enum class Spacing(val eighths: Int) { Standard(0), Roomy(1), Wide(2), Widest(3) }
    enum class Pace { Slow, Normal, Fast }

    /** Retain the original target, including its unmodified story time and selection identity. */
    data class Entry<T>(
        val source: T,
        val text: String,
        val normalGapMs: Long,
        val fastGapMs: Long,
        val timestamp: String? = null,
        val timeRevealed: Boolean = false,
    ) {
        init { require(text.isNotEmpty() && fastGapMs in 0..normalGapMs && timestamp?.isBlank() != true) }
    }

    data class Presentation<T>(
        val entry: Entry<T>,
        val block: Block,
        val gapMs: Long,
        val solid: Boolean,
    ) {
        /** The opaque base covers the entire text area. Keep all optical effects in decorate. */
        inline fun background(base: () -> Unit, decorate: () -> Unit) {
            base()
            if (!solid) decorate()
        }
    }

    data class Control<T>(val row: SettingRow, val preview: Presentation<T>)

    fun <T> present(entry: Entry<T>, type: ScaledType, width: Int, sample: SettingsSample): Presentation<T> {
        val time = entry.timestamp?.takeIf { alwaysTime || entry.timeRevealed }
        val label = if (time == null) entry.text else "${entry.text}\n$time"
        val measured = type.text(label, width, sample.fontScale, sample.bold)
        val block = if (spacing == Spacing.Standard || measured.lines.size == 1) measured else {
            var extra = 0
            val lines = measured.lines.mapIndexed { i, line ->
                val moved = line.copy(baseline = line.baseline + extra)
                if (i < measured.lines.lastIndex) extra += ((line.ascent + line.descent) * spacing.eighths + 7) / 8
                moved
            }
            measured.copy(height = measured.height + extra, lines = lines)
        }
        val normal = entry.normalGapMs
        val gap = when (pace) {
            Pace.Normal -> normal
            Pace.Fast -> entry.fastGapMs
            Pace.Slow -> normal + minOf(normal / 2 + normal % 2, Long.MAX_VALUE - normal)
        }
        return Presentation(entry, block, gap, plain || sample.contrast)
    }

    fun <T> controls(
        excerpt: Entry<T>, type: ScaledType, width: Int, sample: SettingsSample,
        update: ((ReadingComfort) -> ReadingComfort) -> Unit,
    ): List<Control<T>> {
        val preview = present(excerpt, type, width, sample)
        fun row(label: String, effect: String, value: String, change: (ReadingComfort) -> ReadingComfort) =
            Control(SettingRow(label, effect, value, sample = sample) { update(change) }, preview)

        return listOf(
            row("Line spacing", "Leave more space between lines.", spacing.name) {
                it.copy(spacing = Spacing.entries[(it.spacing.ordinal + 1) % Spacing.entries.size])
            },
            row("Plain bubbles", "Put text on a solid background.", if (plain) "On" else "Off") {
                it.copy(plain = !it.plain)
            },
            row("Always show time", "Show message times without tapping.", if (alwaysTime) "On" else "Off") {
                it.copy(alwaysTime = !it.alwaysTime)
            },
            row("Reading pace", "Change the pause before each new line.", pace.name) {
                it.copy(pace = Pace.entries[(it.pace.ordinal + 1) % Pace.entries.size])
            },
        )
    }
}

fun SettingsStore.readingComfort() = ReadingComfort(
    ReadingComfort.Spacing.valueOf(get(LineSpacing).name), get(PlainBubbles), get(AlwaysShowTime),
    ReadingComfort.Pace.valueOf(get(ReadingPace).name),
)

/** Rebuild on settings revisions. A retained row acts on the latest snapshot, writing just its own key. */
fun <T> SettingsStore.readingControls(
    entry: ReadingComfort.Entry<T>, type: ScaledType, width: Int, sample: SettingsSample,
) = readingComfort().controls(entry, type, width, sample) { edit ->
    val old = readingComfort()
    val next = edit(old)
    when {
        next.spacing != old.spacing -> set(LineSpacing, SpacingChoice.valueOf(next.spacing.name))
        next.plain != old.plain -> set(PlainBubbles, next.plain)
        next.alwaysTime != old.alwaysTime -> set(AlwaysShowTime, next.alwaysTime)
        next.pace != old.pace -> set(ReadingPace, PaceChoice.valueOf(next.pace.name))
    }
}
