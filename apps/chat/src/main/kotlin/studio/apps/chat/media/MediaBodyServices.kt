package studio.apps.chat.media

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import studio.apps.chat.timeline.PixelSize
import studio.ui.phone.plugin.PhoneHost

/** The host owns a single immutable registry for the lifetime of its installed title. */
internal interface MediaBodyServices<Row> {
    val bodyRenderers: MediaBodyRegistry<Row, PixelSize>

    fun rendererKey(row: Row): String
}

internal fun <Row> PhoneHost<*, *, *, *, *, MediaBodyServices<Row>>.mediaSlot(row: Row): MediaSlot<Row> =
    services.resolve(row)

internal fun <Row> MediaBodyServices<Row>.resolve(row: Row): MediaSlot<Row> =
    MediaSlot(row, bodyRenderers[rendererKey(row)])

/** Resolve the entry once so the row that was measured always draws with the same renderer. */
@Stable
internal class MediaSlot<Row>(
    private val row: Row,
    private val entry: BodyRenderer<@Composable (Row) -> Unit, (Row) -> PixelSize>,
) {
    val size: PixelSize = entry.reserve(row)

    /** A measured text row or a live status supplies its own layout. No attachment box is needed. */
    @Composable
    fun drawInline() {
        entry.render(row)
    }

    @Composable
    fun draw(modifier: Modifier = Modifier) {
        // The attachment has a fixed reservation. Its caption or transcript can grow below it.
        val bounds = with(LocalDensity.current) { modifier.width(size.width.toDp()).heightIn(min = size.height.toDp()) }
        Box(bounds, propagateMinConstraints = true) { entry.render(row) }
    }
}
