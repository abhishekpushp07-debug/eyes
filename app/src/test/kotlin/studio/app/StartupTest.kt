package studio.app

import android.os.Looper
import android.view.View.MeasureSpec
import androidx.activity.ComponentActivity
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.platform.ComposeView
import kotlinx.coroutines.Dispatchers
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.kernel.AppDispatchers
import java.util.concurrent.atomic.AtomicInteger
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK], application = StudioApp::class)
internal class StartupTest {
    @Test
    fun firstFrameComposesWithoutOpeningFiles() {
        val accesses = AtomicInteger()
        val dispatchers = AppDispatchers(Dispatchers.Main, Dispatchers.Default, Dispatchers.IO)
        val fixture =
            TestGraph(dispatchers, TestPacks()) {
                if (Looper.myLooper() == Looper.getMainLooper()) accesses.incrementAndGet()
            }
        var composed = false
        Robolectric.buildActivity(ComponentActivity::class.java).setup().use { owner ->
            val view = ComposeView(owner.get())
            owner.get().setContentView(view)
            view.setContent {
                DeferredStartup { Startup(fixture.graph).load(null) }
                HubSkeleton()
                SideEffect { composed = true }
            }
            val bounds = MeasureSpec.makeMeasureSpec(SIZE, MeasureSpec.EXACTLY)
            view.measure(bounds, bounds)
            view.layout(ZERO, ZERO, SIZE, SIZE)
            assertTrue(composed)
            assertEquals(ZERO, accesses.get())
        }
    }
}

private const val SIZE = 360
private const val ZERO = 0
