package studio.ui.testkit

import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Build
import android.os.Looper
import android.view.View.MeasureSpec
import androidx.activity.ComponentActivity
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.ComposeView
import com.github.takahirom.roborazzi.captureRoboImage
import org.robolectric.Robolectric
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import java.io.File

public object Shot {
    private const val ORIGIN = 0
    private val validName = Regex("[A-Za-z0-9][A-Za-z0-9._-]*")

    public fun capturePressed(
        name: String,
        config: ShotConfig,
        content: @Composable (MutableInteractionSource) -> Unit,
    ) {
        val source = MutableInteractionSource()
        captureFile(name, config, press = source) { content(source) }
    }

    public fun capture(
        name: String,
        config: ShotConfig = ShotConfig.PhoneTall,
        content: @Composable () -> Unit,
    ) {
        captureFile(name, config, content = content)
    }

    private fun captureFile(
        name: String,
        config: ShotConfig,
        press: MutableInteractionSource? = null,
        content: @Composable () -> Unit,
    ) {
        require(validName.matches(name)) { "Use a simple snapshot name without a path" }
        check(Build.VERSION.SDK_INT.toString() == System.getProperty("studio.shots.sdk")) {
            "Use @Config(sdk = [Config.NEWEST_SDK]) for screenshot tests"
        }
        val qualifiers = RuntimeEnvironment.getQualifiers()
        val scale = RuntimeEnvironment.getFontScale()
        val night = if (config.dark) "night" else "notnight"
        val size = "w${config.widthDp}dp-h${config.heightDp}dp"
        try {
            RuntimeEnvironment.setQualifiers("$size-$night-mdpi")
            RuntimeEnvironment.setFontScale(config.fontScale)
            val golden = File("src/test/snapshots/$name-$size-$night-${config.fontScale}.png")
            render(config, press, content).captureRoboImage(golden)
        } finally {
            RuntimeEnvironment.setQualifiers(qualifiers)
            RuntimeEnvironment.setFontScale(scale)
        }
    }

    private fun render(
        config: ShotConfig,
        press: MutableInteractionSource?,
        content: @Composable () -> Unit,
    ): Bitmap =
        Robolectric.buildActivity(ComponentActivity::class.java).setup().use { controller ->
            val activity = controller.get()
            if (press != null) return@use activity.pressedFrame(config, press, content)
            val view = ComposeView(activity)
            activity.setContentView(view)
            view.setContent(content)
            shadowOf(Looper.getMainLooper()).idle()
            val width = config.widthDp
            val height = config.heightDp
            view.measure(
                MeasureSpec.makeMeasureSpec(width, MeasureSpec.EXACTLY),
                MeasureSpec.makeMeasureSpec(height, MeasureSpec.EXACTLY),
            )
            view.layout(ORIGIN, ORIGIN, width, height)
            Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888).also { view.draw(Canvas(it)) }
        }
}
