package studio.apps.social.reel

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import studio.apps.social.SocialSamples
import studio.apps.social.feed.Person
import studio.apps.social.feed.Picture
import studio.apps.social.feed.PostFace
import studio.apps.social.feed.Said
import studio.apps.social.feed.SmallPrint
import studio.apps.social.feed.Stamp
import studio.kernel.AssetId
import studio.media.video.api.ClipRef
import studio.script.model.story.FilmDef
import studio.script.model.story.FilmSize
import studio.script.model.story.FilmStills
import studio.script.model.story.FilmStrip
import studio.script.model.story.FilmWords
import studio.script.model.story.HeardLine
import studio.script.model.story.MomentMark

/** Invented clips of a man who crosses a room. Numeric literals are scenario inputs. */
@Suppress("MagicNumber")
internal object ReelSamples {
    const val SEEN = "A watch flashes on his wrist"
    const val HEARD = "Who is there?"
    const val WORDS = "Look who came by tonight"
    private const val ROOM = "A man crosses the room. A watch flashes on his wrist."
    private val poster = Picture(AssetId("reel-poster"), 0.5625f, ROOM)

    fun film(id: String = "room"): FilmDef =
        FilmDef(
            AssetId(id),
            FilmSize(100, 25, 720, 1280),
            FilmStills(poster.asset, FilmStrip(AssetId("reel-sheet"), 5, 4)),
            FilmWords(
                listOf(MomentMark(40, 45, SEEN, AssetId("reel-watch"))),
                listOf(HeardLine(38, 60, HEARD)),
            ),
        )

    fun reel(
        id: String = "room",
        film: FilmDef? = film(id),
    ): ReelFace =
        ReelFace(
            PostFace(id, Stamp("", "22:20"), Person(id, "Ann Verghese"), Said(WORDS, poster, ""), SmallPrint(12, 3)),
            film,
            take = film != null,
        )

    fun FilmDef.ref(): ClipRef = ClipRef(id, hasSmall = true, hasLarge = false, size.frames, size.fps)

    /** The man stands further to the right in every still of the sheet, so a shot shows which one was taken. */
    @Composable
    fun Painted(
        asset: AssetId,
        modifier: Modifier,
    ) {
        when (asset.value) {
            "reel-poster" -> {
                Canvas(modifier) { room(Offset.Zero, size, 0f) }
            }

            "reel-watch" -> {
                Canvas(modifier) {
                    room(Offset.Zero, size, 0.4f)
                    drawCircle(
                        Color(0xFFFFD54A),
                        size.minDimension * 0.09f,
                        Offset(
                            size.width * 0.55f,
                            size.height * 0.62f,
                        ),
                    )
                }
            }

            "reel-sheet" -> {
                Canvas(modifier) {
                    val cell = Size(size.width / 5, size.height / 4)
                    for (still in 0 until 20) {
                        room(Offset(still % 5 * cell.width, still / 5 * cell.height), cell, still / 20f)
                    }
                }
            }

            else -> {
                SocialSamples.Painted(asset, modifier)
            }
        }
    }

    private fun DrawScope.room(
        corner: Offset,
        cell: Size,
        way: Float,
    ) {
        drawRect(Color(0xFF3A4A3E), corner, cell)
        drawRect(Color(0xFF6E5B45), corner + Offset(0f, cell.height * 0.75f), Size(cell.width, cell.height * 0.25f))
        val man = corner + Offset(cell.width * (0.1f + way * 0.7f), cell.height * 0.45f)
        drawRect(Color(0xFFE6D8C0), man, Size(cell.width * 0.16f, cell.height * 0.4f))
        drawCircle(Color(0xFFE6D8C0), cell.width * 0.08f, man + Offset(cell.width * 0.08f, -cell.width * 0.08f))
    }
}
