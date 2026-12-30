package studio.apps.casefile

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.dp
import studio.engine.query.CaseFile.MomentKind
import studio.script.model.words.P72Words
import studio.ui.kit.icons.Icons

/** Proved things carry a clip and sealed ones their envelope. No mark says that something is missing or was wrong. */
internal val MomentKind.mark: ImageVector
    get() =
        when (this) {
            MomentKind.FOUND -> Icons.File
            MomentKind.PROVED -> Icons.Attach
            MomentKind.DECIDED -> Icons.ChatBubble
            MomentKind.SEALED -> sealed
            MomentKind.OPENED -> opened
        }

/** The same for whoever hears the page. */
internal val MomentKind.word: String
    get() =
        when (this) {
            MomentKind.FOUND -> P72Words.FOUND
            MomentKind.PROVED -> P72Words.PROVED
            MomentKind.DECIDED -> P72Words.DECIDED
            MomentKind.SEALED -> P72Words.SEALED
            MomentKind.OPENED -> P72Words.OPENED
        }

private val sealed by lazy { envelope("Sealed", "M2 6L12 13L22 6") }
private val opened by lazy { envelope("Opened", "M2 6L12 1L22 6M2 6L12 13L22 6") }

private fun envelope(
    name: String,
    flap: String,
): ImageVector =
    ImageVector
        .Builder(name, SIDE.dp, SIDE.dp, SIDE.toFloat(), SIDE.toFloat())
        .addPath(
            addPathNodes("M2 6H22V20H2Z$flap"),
            stroke = SolidColor(Color.Black),
            strokeLineWidth = STROKE,
            strokeLineJoin = StrokeJoin.Round,
        ).build()

private const val SIDE = 24
private const val STROKE = 1.8f
