package studio.surfaces

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import studio.kernel.AssetId
import studio.kernel.StoryClock
import studio.kernel.StoryDate
import studio.kernel.StoryInstant
import studio.script.model.story.DarkSpan
import studio.script.model.story.FeedCamera
import studio.script.model.story.FeedExit
import studio.script.model.story.FeedFilm
import studio.script.model.story.FeedRecord
import studio.script.model.story.FilmDef
import studio.script.model.story.FilmSize
import studio.script.model.story.FilmStills
import studio.script.model.story.FilmStrip
import studio.script.model.story.FilmTable
import studio.script.model.story.WallClock
import studio.script.model.story.WallFeed
import studio.script.model.story.WallSpan
import studio.script.model.story.WallSpec

/** An invented wall of up to six cameras. Somebody walks through the yard, up the stairs and along the corridor. */
@Suppress("MagicNumber") // Minutes, places and colours of drawings that mean nothing.
internal object WallSample {
    const val SECOND = 1_000L
    const val MINUTE = 60 * SECOND
    private val names = listOf("Yard", "Stairs", "Corridor", "Gate", "Store", "Roof")
    private val walks =
        listOf(
            listOf(100, 401, 860),
            listOf(250, 409, 700),
            listOf(418, 660),
            listOf(20, 860),
            listOf(130, 420),
            listOf(530),
        )
    private val exits =
        mapOf(
            "yard" to FeedExit("door", "Door", listOf(0.94, 0.3, 0.06, 0.5), listOf("stairs", "gate")),
            "corridor" to FeedExit("hatch", "Hatch", listOf(0.3, 0.0, 0.3, 0.08), listOf("store", "roof")),
            "stairs" to FeedExit("top", "Upstairs", listOf(0.94, 0.1, 0.06, 0.5), listOf("corridor", "gate")),
        )
    private val hues = listOf(0xFF3B5566, 0xFF5A4A66, 0xFF4E6152, 0xFF2F4A6B, 0xFF66543B, 0xFF45475C)

    val films by lazy { FilmTable(names.map(::film)) }

    /** Four cameras, the last four minutes ahead. Set right, it shows that nobody saw the minutes 15 to 18. */
    fun wrong(): WallClock {
        val hole = DarkSpan(15 * MINUTE, 18 * MINUTE)
        return clock(4, listOf(hole), mapOf("gate" to 4 * MINUTE), hole)
    }

    fun clock(
        cameras: Int,
        dark: List<DarkSpan> = emptyList(),
        fast: Map<String, Long> = emptyMap(),
        hole: DarkSpan? = null,
    ): WallClock {
        val ids = names.take(cameras).map(String::lowercase)
        val feeds =
            names.take(cameras).mapIndexed { index, name ->
                val id = name.lowercase()
                val films = walks[index].map { FeedFilm(AssetId("$id-film"), it * SECOND) }
                WallFeed(
                    id,
                    name,
                    FeedCamera(AssetId("$id-quiet"), fast[id] ?: 0),
                    FeedRecord(films, if (index == cameras - 2) dark else listOfNotNull(hole)),
                    listOfNotNull(exits[id]?.takeIf { exit -> exit.to.all { to -> to in ids } }),
                )
            }
        val start = StoryInstant(StoryDate(2026, 3, 4), StoryClock(22 * 60))
        return WallClock(WallSpec("north", -1, WallSpan(start, 20 * MINUTE), feeds), films)
    }

    val stills: Map<AssetId, ImageBitmap> by lazy {
        names
            .flatMapIndexed { index, name ->
                val id = name.lowercase()
                val color = Color(hues[index])
                listOf(
                    AssetId("$id-quiet") to sheet(1, 1) { room(color, index) },
                    AssetId("$id-strip") to
                        sheet(4, 2) { still ->
                            room(color, index)
                            walker(0.1f + 0.8f * still / 7, still % 2 == 0)
                        },
                )
            }.toMap()
    }

    private fun film(name: String): FilmDef {
        val id = name.lowercase()
        val strip = FilmStrip(AssetId("$id-strip"), 4, 2)
        return FilmDef(AssetId("$id-film"), FilmSize(200, 25, 640, 360), FilmStills(strip.sheet, strip))
    }

    private fun sheet(
        columns: Int,
        rows: Int,
        draw: DrawScope.(Int) -> Unit,
    ): ImageBitmap {
        val image = ImageBitmap(columns * CELL_WIDE, rows * CELL_HIGH)
        val whole = Size(image.width.toFloat(), image.height.toFloat())
        CanvasDrawScope().draw(Density(1f), LayoutDirection.Ltr, Canvas(image), whole) {
            repeat(columns * rows) { still ->
                val left = still % columns * CELL_WIDE.toFloat()
                translate(left, still / columns * CELL_HIGH.toFloat()) { draw(still) }
            }
        }
        return image
    }

    private fun DrawScope.room(
        color: Color,
        kind: Int,
    ) {
        val room = Size(CELL_WIDE.toFloat(), CELL_HIGH.toFloat())
        drawRect(Brush.verticalGradient(listOf(color, Color.Black), 0f, room.height * 1.6f), size = room)
        drawRect(Color.Black, Offset(0f, room.height * 0.66f), Size(room.width, room.height * 0.34f), alpha = 0.3f)
        val door = room.width * (0.2f + 0.12f * kind)
        drawRect(Color(0xFF2A2320), Offset(door, room.height * 0.24f), Size(40f, room.height * 0.42f))
        drawRect(Color(0xFFF1C877), Offset((door + 120f) % 250f, room.height * 0.2f), Size(34f, 30f))
    }

    private fun DrawScope.walker(
        part: Float,
        wide: Boolean,
    ) {
        val x = CELL_WIDE * part
        val ground = CELL_HIGH * 0.88f
        val step = if (wide) 13f else 4f
        val coat = Color(0xFFD9D3BC)
        for (leg in listOf(-step, step)) {
            drawLine(Color(0xFF20242A), Offset(x, ground - 34f), Offset(x + leg, ground), 7f, StrokeCap.Round)
        }
        drawRoundRect(coat, Offset(x - 12f, ground - 78f), Size(24f, 50f), CornerRadius(8f))
        drawCircle(Color(0xFFB98D6B), 9f, Offset(x, ground - 88f))
        drawLine(Color(0xFF14171C), Offset(x - 15f, ground - 95f), Offset(x + 15f, ground - 95f), 5f, StrokeCap.Round)
    }

    private const val CELL_WIDE = 320
    private const val CELL_HIGH = 180
}
