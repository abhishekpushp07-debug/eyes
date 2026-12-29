package studio.surfaces.field

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import studio.kernel.AssetId
import studio.kernel.StoryClock
import studio.kernel.StoryDate
import studio.kernel.StoryInstant
import studio.script.model.story.FieldBrief

/** A gate across a lane, once empty, once with a van, once with somebody at the small door. */
@Suppress("MagicNumber") // Frames, minutes and the measures of a drawing.
internal object GateSample {
    val watch =
        FieldBrief.Watch(
            clip = AssetId("gate"),
            shots = 3,
            sights =
                listOf(
                    FieldBrief.Sight(0, "The gate is shut. One lamp burns.", AssetId("gate-shut")),
                    FieldBrief.Sight(600, "A van waits with its lights off.", AssetId("gate-van")),
                    FieldBrief.Sight(1_200, "Somebody with an umbrella opens the small door.", AssetId("gate-door")),
                    FieldBrief.Sight(1_800, "The gate is shut again.", AssetId("gate-again")),
                ),
        )
    val evening = StoryInstant(StoryDate(2024, 11, 5), StoryClock(21 * 60 + 40))

    private val pictures = watch.sights.associate { sight -> checkNotNull(sight.still) to draw(sight.frame) }

    val stills: Stills = { pictures[it] }

    fun scene(
        kept: List<Int> = emptyList(),
        elapsedMs: Long = 0,
    ) = Watch(watch.clip, WatchLine(watch.sights, evening, watch.fps), Roll(watch.shots, kept), elapsedMs)

    private fun draw(frame: Int): ImageBitmap {
        val picture = ImageBitmap(960, 640)
        CanvasDrawScope().draw(Density(1f), LayoutDirection.Ltr, Canvas(picture), Size(960f, 640f)) {
            lane()
            when (frame) {
                600 -> van()
                1_200 -> visitor()
            }
        }
        return picture
    }

    private fun DrawScope.lane() {
        drawRect(Brush.verticalGradient(listOf(Color(0xFF10161F), Color(0xFF243140))))
        drawRect(Color(0xFF1A222C), Offset(0f, 470f), Size(960f, 170f))
        drawRect(Color(0xFF2E3B48), Offset(0f, 210f), Size(250f, 270f))
        drawRect(Color(0xFF2E3B48), Offset(700f, 170f), Size(260f, 310f))
        repeat(9) { drawRect(Color(0xFF4A5866), Offset(262f + it * 48f, 230f), Size(14f, 250f)) }
        drawRect(Color(0xFF4A5866), Offset(250f, 250f), Size(450f, 12f))
        drawCircle(Color(0x40FFD79A), 120f, Offset(760f, 190f))
        drawCircle(Color(0xFFFFE2B0), 13f, Offset(760f, 190f))
    }

    private fun DrawScope.van() {
        drawRect(Color(0xFF0B0F14), Offset(300f, 380f), Size(270f, 110f))
        drawRect(Color(0xFF16202A), Offset(500f, 395f), Size(56f, 40f))
        drawCircle(Color(0xFF05080B), 25f, Offset(355f, 490f))
        drawCircle(Color(0xFF05080B), 25f, Offset(515f, 490f))
    }

    private fun DrawScope.visitor() {
        drawRect(Color(0xFFFFD79A), Offset(720f, 330f), Size(62f, 150f))
        drawRect(Color(0xFF0B0F14), Offset(738f, 385f), Size(24f, 95f))
        drawArc(Color(0xFF0B0F14), 180f, 180f, true, Offset(698f, 335f), Size(104f, 70f))
    }
}
