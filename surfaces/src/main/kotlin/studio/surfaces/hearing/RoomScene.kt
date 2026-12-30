package studio.surfaces.hearing

import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import studio.ui.kit.tokens.ColorTokens

/** Those who sit in one place, with what stands before them. */
private class Layer(
    private val beams: List<Beam>,
    private val people: List<Figure>,
    private val desk: Desk?,
) {
    fun draw(scope: DrawScope) {
        for (at in beams.indices) beams[at].draw(scope)
        for (at in people.indices) people[at].draw(scope)
        desk?.draw(scope)
    }
}

/** The room as he sees it from his chair. It is made once for a size; light and standing up only fade and move what is there. */
internal fun Modifier.drawnRoom(
    plan: RoomPlan,
    present: List<Presence>,
    colors: ColorTokens,
): Modifier =
    drawWithCache {
        val room = if (plan.across) ::underTheLamp else ::hearingRoom
        val drawn = room(size, plan, present, RoomTones(colors))
        onDrawBehind { drawn() }
    }

/** A high wall, the bench before it, the other side and the witness, and nearest his own side with its back to him. */
private fun hearingRoom(
    size: Size,
    plan: RoomPlan,
    present: List<Presence>,
    tones: RoomTones,
): DrawScope.() -> Unit {
    val light = Offset(size.width * MIDDLE, size.height * WALL_LIGHT)
    val wall = Brush.radialGradient(listOf(tones.wall, tones.corner), light, size.width * WALL_REACH)
    val layers =
        Spot.entries.map { spot ->
            val seated = plan.places.withIndex().filter { it.value.spot == spot }
            Layer(
                seated.map { (at, place) -> Beam(size, place.x * size.width, START..spot.lamp, tones, present[at]) },
                seated.map { (at, place) -> person(size, place, at, tones, present[at]) },
                spot.desk()?.takeIf { seated.isNotEmpty() }?.let { shape ->
                    Desk(
                        size,
                        seated.minOf { it.value.x } * size.width..seated.maxOf { it.value.x } * size.width,
                        shape,
                        tones,
                        seated.map { present[it.index] },
                    )
                },
            )
        }
    return {
        drawRect(wall)
        for (pillar in PILLARS) {
            val x = size.width * pillar
            drawLine(tones.seam, Offset(x, START), Offset(x, size.height * HORIZON), size.height * THIN)
        }
        drawRect(tones.floor, Offset(START, size.height * HORIZON), size)
        for (at in layers.indices) {
            if (at == Spot.OURS.ordinal) rail(size, tones)
            layers[at].draw(this)
        }
    }
}

private fun Spot.desk(): DeskShape? =
    when (this) {
        Spot.BENCH -> DeskShape.BENCH
        Spot.THEIRS, Spot.WITNESS -> DeskShape.SIDE
        else -> null
    }

private fun person(
    size: Size,
    place: Place,
    at: Int,
    tones: RoomTones,
    presence: Presence,
): Figure {
    val unit = size.height * place.spot.size
    val head = Offset(place.x * size.width, place.spot.y * size.height)
    val foot = size.height * if (place.spot == Spot.BENCH) BENCH_TOP else END
    val outline = facing(Bearing.entries[at % Bearing.entries.size], head, unit, foot + unit)
    // Whoever is nearest would cover the bench by standing up as far as the others.
    val rise = if (place.spot == Spot.OURS) NEAR_RISE else RISE
    return Figure(outline, unit, Offset(START, -END), Offset(START, -rise), tones, presence)
}

/** One lamp over one table is all the light there is. Whoever speaks has more of it on the face. */
private fun underTheLamp(
    size: Size,
    plan: RoomPlan,
    present: List<Presence>,
    tones: RoomTones,
): DrawScope.() -> Unit {
    val middle = size.width * MIDDLE
    val always = Presence(ON, ON)
    val beam = Beam(size, middle, LAMP..TABLE_LIGHT, tones, always)
    val desk = Desk(size, middle..middle, DeskShape.TABLE, tones, listOf(always))
    val people =
        plan.places.mapIndexed { at, place ->
            val unit = size.height * place.spot.size
            val head = Offset(place.x * size.width, place.spot.y * size.height)
            val left = head.x > middle
            val outline = sideways(Bearing.entries[at % Bearing.entries.size], head, unit, toTheLeft = left)
            val across = if (left) -END else END
            Figure(outline, unit, Offset(across, -MIDDLE), Offset(across * LEAN, START), tones, present[at])
        }
    val glow =
        Brush.radialGradient(
            listOf(tones.wall, tones.dark),
            Offset(middle, size.height * MIDDLE),
            size.width * GLOW_REACH,
        )
    val shade =
        Path().apply {
            moveTo(middle - size.height * SHADE_TOP, size.height * CORD)
            lineTo(middle + size.height * SHADE_TOP, size.height * CORD)
            lineTo(middle + size.height * SHADE_FOOT, size.height * LAMP)
            lineTo(middle - size.height * SHADE_FOOT, size.height * LAMP)
            close()
        }
    return {
        drawRect(glow)
        beam.draw(this)
        drawLine(tones.wood, Offset(middle, START), Offset(middle, size.height * CORD), size.height * THIN)
        drawPath(shade, tones.wood)
        desk.draw(this)
        for (at in people.indices) people[at].draw(this)
        rail(size, tones)
    }
}

/** The lower edge, where the names stand. His own side sits before it. */
private fun DrawScope.rail(
    size: Size,
    tones: RoomTones,
) = drawRect(tones.night, Offset(START, size.height * RAIL), size)

/** On a picture the names need a dark ground to stand on. */
internal fun Modifier.lowerThird(colors: ColorTokens): Modifier =
    drawWithCache {
        val shade = Brush.verticalGradient(SCRIM_FROM to Color.Transparent, END to colors.onPaper)
        onDrawBehind { drawRect(shade) }
    }

private val ON = mutableFloatStateOf(END)
private val PILLARS = floatArrayOf(FIRST_PILLAR, END - FIRST_PILLAR)
private const val TABLE_LIGHT = 0.62f
private const val FIRST_PILLAR = 0.335f
private const val MIDDLE = 0.5f
private const val HORIZON = 0.66f
private const val RAIL = 0.86f
private const val WALL_LIGHT = 0.1f
private const val WALL_REACH = 0.62f
private const val RISE = 0.45f
private const val NEAR_RISE = 0.2f
private const val LEAN = 0.3f
private const val CORD = 0.1f
private const val LAMP = 0.2f
private const val SHADE_TOP = 0.05f
private const val SHADE_FOOT = 0.17f
private const val GLOW_REACH = 0.42f
private const val SCRIM_FROM = 0.35f
