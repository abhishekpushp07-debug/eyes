package studio.app.book3

import android.graphics.Bitmap
import android.graphics.Matrix
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.ImageShader
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.isSupported
import studio.panel.ScreenMark
import studio.script.model.seal.BuildMark

/** As long as an invited player is in a title, his mark lies over all that he sees. Nobody else has a desk. */
@Composable
internal fun Marked(panel: PanelHost) {
    val desk by panel.desk.collectAsState()
    val mark = remember(desk) { desk?.page?.value?.mark }
    mark?.let { MarkLayer(it) }
}

/** One tile as wide as the screen, smoothed, and again below itself. It takes no touch and says nothing to a reader. */
@Composable
internal fun MarkLayer(mark: BuildMark) {
    val tile = remember(mark) { tileOf(mark) }
    Spacer(
        Modifier.fillMaxSize().drawWithCache {
            val shader = ImageShader(tile, TileMode.Repeated, TileMode.Repeated)
            val cell = size.width / ScreenMark.SIDE
            shader.setLocalMatrix(Matrix().apply { setScale(cell, cell) })
            val brush = ShaderBrush(shader)
            val ways = ways()
            onDrawBehind { for (way in ways) drawRect(brush, blendMode = way) }
        },
    )
}

/**
 * The first takes from what is dark, the second from what is light. Android 8 and 9 know only the second, so there a
 * picture of a dark page names nobody. Drawn there all the same, the first would hide the whole story behind its tile.
 */
internal fun ways() = listOf(BlendMode.ColorBurn, BlendMode.Modulate).filter { it.isSupported() }

private fun tileOf(mark: BuildMark) =
    Bitmap
        .createBitmap(ScreenMark.tile(mark), ScreenMark.SIDE, ScreenMark.SIDE, Bitmap.Config.ARGB_8888)
        .asImageBitmap()
