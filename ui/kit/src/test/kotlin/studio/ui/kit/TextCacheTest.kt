package studio.ui.kit

import android.os.Looper
import androidx.activity.ComponentActivity
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.sp
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import studio.ui.kit.text.TextCache
import studio.ui.kit.text.rememberTextCache
import kotlin.test.assertEquals
import kotlin.test.assertNotSame
import kotlin.test.assertSame

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class TextCacheTest {
    @Test
    fun reusesLayoutsAndEvictsTheColdestEntry() {
        Robolectric.buildActivity(ComponentActivity::class.java).setup().use { controller ->
            val activity = controller.get()
            val view = ComposeView(activity)
            activity.setContentView(view)
            lateinit var cache: TextCache
            view.setContent { cache = rememberTextCache(SIZE) }
            shadowOf(Looper.getMainLooper()).idle()
            val style = TextStyle(fontSize = FONT.sp)

            fun line(index: Int) = cache.layout("Message $index", style, WIDTH)
            val original = List(SIZE, ::line)
            assertEquals(SIZE, cache.misses)
            original.forEachIndexed { index, value -> assertSame(value, line(index)) }
            assertEquals(SIZE, cache.hits)
            assertEquals(SIZE, cache.misses)
            line(FIRST)
            line(SIZE)
            assertSame(original.first(), line(FIRST))
            assertNotSame(original[SECOND], line(SECOND))
            assertNotSame(original.first(), cache.layout("Message $FIRST", style, WIDTH.inc()))
            assertEquals(SIZE + EXTRA, cache.misses)
            assertNotSame(cache.layout("Aa", style, WIDTH), cache.layout("BB", style, WIDTH))
        }
    }

    private companion object {
        const val WIDTH = 240
        const val FONT = 16
        const val SIZE = 300
        const val FIRST = 0
        const val SECOND = 1
        const val EXTRA = 3
    }
}
