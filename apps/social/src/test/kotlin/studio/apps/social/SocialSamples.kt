package studio.apps.social

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import kotlinx.collections.immutable.persistentListOf
import studio.apps.social.story.StoryCard
import studio.apps.social.story.StoryLife
import studio.kernel.AssetId
import studio.script.model.Words
import studio.ui.kit.LocalStudioLexicon

/** Invented stories of people with dull names. Numeric literals are scenario inputs. */
@Suppress("MagicNumber")
internal object SocialSamples {
    const val DAY = 1_440
    private val night = AssetId("img/night")
    private val fresh = StoryCard("full", "Ann", StoryLife(DAY, DAY, "23:47"), AssetId("img/table"))
    val lasting =
        persistentListOf(
            fresh,
            fresh.copy(id = "half", name = "Ben", life = StoryLife(DAY / 2, DAY, "11:58"), picture = night),
            fresh.copy(id = "words", name = "Kabir", picture = null, words = "Never sleeping again."),
        )
    val ending =
        persistentListOf(
            fresh.copy(id = "last", name = "Ann", life = StoryLife(40, DAY, "00:38")),
            StoryCard("ended", "Mira", StoryLife(0, DAY, "08:10")),
            fresh.copy(id = "last seen", name = "Ben", life = StoryLife(9, DAY, "00:07", seen = true)),
        )

    /** Both seen, the first in its last hour. That is half of its life, so the thickness of its line is no small matter. */
    val short =
        persistentListOf(
            fresh.copy(id = "hour", name = "Ann", life = StoryLife(50, 90, "00:48", seen = true)),
            fresh.copy(id = "calm", name = "Ben", life = StoryLife(70, 90, "01:08", seen = true)),
        )
    val held =
        persistentListOf(
            fresh.copy(id = "seen", name = "Ben", life = StoryLife(900, DAY, "15:00", seen = true)),
            fresh.copy(id = "kept", name = "Kabir", life = StoryLife(300, DAY, "05:00", kept = true)),
            fresh.copy(id = "kept, ended", name = "Mira", life = StoryLife(0, DAY, "08:10", kept = true)),
        )

    /** A painted stand-in, so that a picture in a shot is not a grey box. */
    @Composable
    fun Painted(
        asset: AssetId,
        modifier: Modifier,
    ) {
        Canvas(modifier) {
            when (asset.value) {
                "img/night" -> {
                    drawRect(Color(0xFF17213A))
                    drawCircle(Color(0xFFF3E6B8), size.minDimension * 0.07f, at(0.75f, 0.2f))
                    for (i in 0..5) block(0xFF0A0F1C, i * 0.17f, 0.5f + i % 3 * 0.08f, Size(0.15f, 0.6f))
                }

                "img/table" -> {
                    drawRect(Color(0xFF4A3021))
                    block(0xFF8A5E3E, 0f, 0.55f, Size(1f, 0.45f))
                    drawCircle(Color(0xFFEFE7DA), size.minDimension * 0.16f, at(0.35f, 0.62f))
                    block(0xFFD9CDB8, 0.62f, 0.5f, Size(0.22f, 0.3f))
                }

                else -> {
                    drawRect(Color(0xFFA08C74))
                    drawCircle(Color(0xFF6B4630), size.minDimension * 0.26f, at(0.5f, 0.42f))
                    block(0xFF2F4858, 0.15f, 0.7f, Size(0.7f, 0.3f))
                }
            }
        }
    }

    private fun DrawScope.at(
        x: Float,
        y: Float,
    ) = Offset(size.width * x, size.height * y)

    private fun DrawScope.block(
        color: Long,
        x: Float,
        y: Float,
        part: Size,
    ) = drawRect(Color(color), at(x, y), Size(size.width * part.width, size.height * part.height))
}

internal const val ENGLISH = "en"
internal const val HINDI = "hi"

@Composable
internal fun spokenIn(
    language: String,
    content: @Composable () -> Unit,
) {
    CompositionLocalProvider(LocalStudioLexicon provides Words.of(language), content = content)
}
