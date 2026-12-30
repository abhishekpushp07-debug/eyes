package studio.script.model.ir

import studio.kernel.AssetId

private val written = Regex("""moment\(\s*([^,\s]+)\s*,\s*(\d+)\s*(?:,\s*(\d+)\s*)?\)""")

/** The source of a pin that is one picture of a clip, as a writer types it: `moment(clip, 310, 4)`. Null for every other source. */
public fun pictureSource(source: String): Moment? {
    val (name, frame, within) = written.matchEntire(source)?.destructured ?: return null
    val clip = AssetId.of(name).getOrNull() ?: return null
    val number = frame.toIntOrNull() ?: return null
    return if (within.isEmpty()) Moment(clip, number) else within.toIntOrNull()?.let { Moment(clip, number, it) }
}
