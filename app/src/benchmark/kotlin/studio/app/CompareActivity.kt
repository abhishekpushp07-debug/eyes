package studio.app

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.os.Bundle
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.text.BasicText
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import studio.kernel.TitleId
import studio.script.model.pack.PackCodec
import studio.surfaces.compare.comparePictures
import studio.ui.kit.Studio
import studio.ui.kit.StudioTheme
import kotlin.math.min

/** This activity exists only in the benchmark build. No save, progress or network access is needed. */
public class CompareActivity : ComponentActivity() {
    @OptIn(ExperimentalComposeUiApi::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val title = TitleId.of(intent.getStringExtra("title").orEmpty()).getOrNull() ?: return finish()
        if (intent.getIntExtra("imageWidth", ZERO) != WIDTH ||
            intent.getIntExtra("imageHeight", ZERO) != HEIGHT
        ) {
            return finish()
        }
        val path = "titles/${title.value}/s1/e01.pack"
        if (title.value !in assets.list("titles").orEmpty()) return finish()
        val data = assets.open(path).use { it.readBytes() }
        val pack = checkNotNull(PackCodec.V1.decode(data).getOrNull())
        val prompt = pack.interactions.first { it.tool == "compare" }.prompt
        val display = resources.displayMetrics
        val scale = min(ONE, min(display.widthPixels.toFloat() / WIDTH, display.heightPixels.toFloat() / HEIGHT))
        val first = layer(false, scale)
        val last = layer(true, scale)
        val bytes = first.allocationByteCount.toLong() + last.allocationByteCount
        val window = display.widthPixels.toLong() * display.heightPixels * PIXEL_BYTES
        Log.i("CompareFrames", "bytes=$bytes window=$window")
        check(bytes <= window * PAIR)
        setContent {
            StudioTheme {
                val screen =
                    Modifier.fillMaxSize().background(Studio.colors.surface0).semantics {
                        testTagsAsResourceId =
                            true
                    }
                Column(screen) {
                    BasicText(prompt, style = Studio.type.header.copy(color = Studio.colors.onSurfaceHigh))
                    comparePictures(prompt) { first.asImageBitmap() to last.asImageBitmap() }
                }
            }
        }
    }

    /** A 1600 × 1200 synthetic pair rasterised once, directly at the current window's sampling scale. */
    private fun layer(
        later: Boolean,
        scale: Float,
    ): Bitmap {
        val bitmap = Bitmap.createBitmap((WIDTH * scale).toInt(), (HEIGHT * scale).toInt(), Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.scale(scale, scale)
        canvas.drawColor(Color.parseColor(if (later) "#274558" else "#48687A"))
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        paint.color = Color.parseColor("#162B35")
        for (column in ZERO until WIDTH step STEP) {
            val x = column.toFloat()
            canvas.drawRect(x, ORIGIN, x + BAR, HEIGHT.toFloat(), paint)
        }
        paint.color = Color.parseColor("#F8DBA0")
        val x = WIDTH / HALF
        val y = HEIGHT / HALF
        canvas.drawRoundRect(x - PLATE, y - EDGE, x + PLATE, y + EDGE, RADIUS, RADIUS, paint)
        paint.color = Color.parseColor("#283739")
        paint.textSize = TEXT
        paint.textAlign = Paint.Align.CENTER
        canvas.drawText(if (later) "104" else "103", x, y + OFFSET, paint)
        return bitmap
    }

    private companion object {
        const val WIDTH = 1600
        const val HEIGHT = 1200
        const val PAIR = 2
        const val PIXEL_BYTES = 4
        const val ZERO = 0
        const val ONE = 1f
        const val ORIGIN = 0f
        const val HALF = 2f
        const val STEP = 120
        const val BAR = 28f
        const val PLATE = 300f
        const val EDGE = 160f
        const val RADIUS = 24f
        const val TEXT = 170f
        const val OFFSET = 60f
    }
}
