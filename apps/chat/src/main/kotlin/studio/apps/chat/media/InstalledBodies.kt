package studio.apps.chat.media

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import studio.apps.chat.timeline.PixelSize

private const val INTRINSIC = 0

internal sealed interface InstalledRow {
    val key: String
    val bounds: PixelSize
}

internal typealias InstalledEntry = BodyRenderer<@Composable (InstalledRow) -> Unit, (InstalledRow) -> PixelSize>

private class InlineRow(
    override val key: String,
    override val bounds: PixelSize,
    val draw: @Composable () -> Unit,
) : InstalledRow

/** A ride's status owns its changing height. The timeline measures text before composing a row. */
internal val intrinsicRide = PixelSize(INTRINSIC, INTRINSIC)

/** One immutable registry for each service installation. Renderer entries retain no session or item. */
internal object InstalledBodies : MediaBodyServices<InstalledRow> {
    private val fallback = attachmentEntry("attachment")

    override val bodyRenderers =
        checkNotNull(
            BodyRenderers
                .build(fallback, standard = { kind ->
                    when (kind) {
                        "text", "ride" -> {
                            InstalledEntry(
                                { row -> if (row is InlineRow) row.draw() else fallback.render(row) },
                                InstalledRow::bounds,
                            )
                        }

                        else -> {
                            attachmentEntry(kind)
                        }
                    }
                })
                .getOrNull(),
        )

    override fun rendererKey(row: InstalledRow): String = row.key
}

@Composable
internal fun registeredRow(
    kind: String,
    bounds: PixelSize,
    content: @Composable () -> Unit,
) {
    val bodies = LocalMedia.current?.media?.bodies ?: InstalledBodies
    val slot = remember(bodies, kind, bounds, content) { bodies.resolve(InlineRow(kind, bounds, content)) }
    slot.drawInline()
}
