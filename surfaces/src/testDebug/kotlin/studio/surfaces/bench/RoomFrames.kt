@file:Suppress("MagicNumber")

package studio.surfaces.bench

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.unit.dp
import kotlinx.collections.immutable.persistentListOf
import studio.kernel.AssetId
import studio.script.model.story.LayerKind
import studio.script.model.story.SoundBench
import studio.script.model.story.SoundLayer
import studio.script.model.story.SoundMark
import studio.ui.kit.Studio

/** A room with a hum at [low] and its double. Somebody speaks in it all the time, which two rooms side by side never show. */
internal class HumRoom(
    note: String,
    private val low: Int,
    text: String,
) {
    val bench: SoundBench =
        SoundBench(
            AssetId(note),
            AssetId("$note-layers"),
            LENGTH,
            listOf(
                SoundLayer(LayerKind.VOICE, 0, 0, AssetId("$note-voice")),
                SoundLayer(LayerKind.ROOM, 2, 2, AssetId("$note-room")),
            ),
            listOf(SoundMark("said", 0L, LENGTH, "Someone talks", 0), SoundMark("hum", 0L, LENGTH, text, 2)),
        ).also { check(it.valid()) }

    @Composable
    fun side(
        name: String,
        placeMs: Long,
    ): RoomSide {
        val colors = Studio.colors
        val light = layerLight(LayerKind.ROOM)
        return remember(colors) {
            val inks = listOf(LayerInk(LayerKind.ROOM, picture(), light))
            RoomSide(name, bench, StripScene(bench, inks, colors.surface1, colors.outline), Reel(placeMs))
        }
    }

    private fun picture(): ImageBitmap {
        val columns = (LENGTH / SoundBench.FRAME_MS).toInt()
        val image = ImageBitmap(columns, 128)
        val pen = Canvas(image)
        for ((top, high, light) in listOf(Triple(29, 6, 0.95f), Triple(low, 3, 0.9f), Triple(low - 24, 2, 0.6f))) {
            val paint = Paint().also { it.color = Color.White.copy(alpha = light) }
            pen.drawRect(Rect(0f, top.toFloat(), columns.toFloat(), (top + high).toFloat()), paint)
        }
        return image
    }

    private companion object {
        const val LENGTH = 20_000L
    }
}

internal val office = HumRoom("office", low = 112, text = "A low even hum")
internal val officeAgain = HumRoom("office-again", low = 112, text = "A low even hum")
internal val garage = HumRoom("garage", low = 98, text = "A higher hum, a little rough")

internal val roomFrames: Map<String, @Composable () -> Unit> =
    mapOf(
        "rooms-same" to { roomsFrame(officeAgain) },
        "rooms-different" to { roomsFrame(garage, Heard.OTHER) },
        "rooms-none-yet" to { roomsFrame(null) },
    )

@Composable
private fun roomsFrame(
    other: HumRoom?,
    heard: Heard? = null,
) {
    val here = office.side(HERE, 8_000L)
    val there = other?.side(THERE.first(), 12_000L)
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        twoRooms(here, there, { heard }, words = true, Modifier.fillMaxWidth().height(300.dp))
        roomNames(THERE, if (there == null) null else 0, {})
        if (there != null) turnKey(heard != null, {})
    }
}

private const val HERE = "Mira, Monday 21:14"
private val THERE = persistentListOf("Kabir, Tuesday 09:02", "Mira, Friday 18:40")
