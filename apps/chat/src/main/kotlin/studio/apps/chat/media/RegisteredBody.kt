package studio.apps.chat.media

import androidx.compose.runtime.Composable
import studio.apps.chat.timeline.PixelSize
import studio.kernel.Outcome

/** The same entry supplies measurement and drawing to the timeline, including for unrecognized kinds. */
internal typealias MediaBodyRegistry<Row, Size> = BodyRenderers<@Composable (Row) -> Unit, (Row) -> Size>

@Composable
internal fun registeredBody(
    renderers: MediaBodyRegistry<MediaReservation, PixelSize>,
    kind: String,
    row: MediaReservation,
) {
    renderers[kind].render(row)
}

internal typealias MediaDraw = @Composable (MediaReservation) -> Unit
internal typealias MediaEntry = BodyRenderer<MediaDraw, (MediaReservation) -> PixelSize>

/** Keep the timeline's own text measurement and use the same reservation policy for all attachment paths. */
internal fun mediaRenderers(
    text: MediaEntry,
    placeholder: MediaDraw,
    draw: (String) -> MediaDraw,
    extensions: List<Pair<String, MediaEntry>> = emptyList(),
): Outcome<MediaBodyRegistry<MediaReservation, PixelSize>> {
    val fallback = MediaEntry(placeholder, MediaReservation::measure)
    return BodyRenderers.build(
        fallback,
        standard = { kind -> if (kind == "text") text else MediaEntry(draw(kind), MediaReservation::measure) },
        extensions = extensions,
    )
}
