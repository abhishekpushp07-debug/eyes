package studio.render.scene3d

import android.app.UiAutomation
import android.hardware.display.DisplayManager
import android.view.Display
import android.view.Surface
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import studio.render.scene3d.api.ViewerState
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

class FilamentLifecycleTest {
    @Test
    fun repeatedOpeningAndClosingReturnsToTheWarmedBaseline() =
        runBlocking {
            withScene { scene ->
                // Warm the shared engine and its desk rig once before taking the baseline.
                reader().use { target ->
                    scene.open(fixture()).use { viewer ->
                        viewer.attach(target.surface, SIDE, SIDE)
                        viewer.awaitModel()
                        val count = viewer.frameCount
                        delay(REST_MS)
                        assertEquals("idle frames", count, viewer.frameCount)
                    }
                }
                val baseline = scene.live
                repeat(CYCLES) { index ->
                    reader().use { target ->
                        scene.open(fixture()).use { viewer ->
                            viewer.attach(target.surface, SIDE, SIDE)
                            viewer.awaitModel()
                        }
                    }
                    assertEquals("cycle $index", baseline, scene.live)
                }
            }
        }

    @Test
    fun replacementRetiresBothLoadingAndVisibleViewers() =
        runBlocking {
            withScene { scene ->
                val model = fixture()
                val retired = ViewerState.Failed(model.asset, "REPLACED")
                val loading = scene.open(model)
                val visible = scene.open(model)
                assertEquals(retired, loading.state.value)
                reader().use { old ->
                    visible.attach(old.surface, SIDE, SIDE)
                    visible.awaitModel()
                    reader().use { next ->
                        scene.open(model).use { current ->
                            assertEquals(retired, visible.state.value)
                            current.attach(next.surface, SIDE, SIDE)
                            current.awaitModel()
                        }
                    }
                }
            }
        }

    @Test
    fun rotateDuringARealReadAndReattachBeforePublishing() =
        runBlocking {
            val automation = InstrumentationRegistry.getInstrumentation().uiAutomation
            val reading = CountDownLatch(LATCH)
            val resume = CountDownLatch(LATCH)
            val pause = {
                reading.countDown()
                check(resume.await(LIMIT_MS, TimeUnit.MILLISECONDS))
            }
            try {
                withScene(beforeRead = pause) { scene ->
                    scene.open(fixture()).use { viewer ->
                        reader().use { old ->
                            viewer.attach(old.surface, SIDE, SIDE)
                            assertTrue(withContext(Dispatchers.IO) { reading.await(LIMIT_MS, TimeUnit.MILLISECONDS) })
                            assertTrue(viewer.state.value is ViewerState.Loading)
                            viewer.detach()
                        }
                        rotate(automation)
                        reader().use { next ->
                            viewer.attach(next.surface, SIDE, SIDE)
                            resume.countDown()
                            viewer.awaitModel()
                            viewer.detach()
                        }
                    }
                }
            } finally {
                resume.countDown()
                automation.setRotation(UiAutomation.ROTATION_UNFREEZE)
            }
        }

    private suspend fun rotate(automation: UiAutomation) {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val manager = requireNotNull(context.getSystemService(DisplayManager::class.java))
        val display = requireNotNull(manager.getDisplay(Display.DEFAULT_DISPLAY))
        val from = display.rotation
        val sideways = from == Surface.ROTATION_90 || from == Surface.ROTATION_270
        val target = if (sideways) UiAutomation.ROTATION_FREEZE_0 else UiAutomation.ROTATION_FREEZE_90
        withContext(Dispatchers.IO) { assertTrue(automation.setRotation(target)) }
        withTimeout(LIMIT_MS) {
            while (display.rotation == from) delay(TICK_MS)
        }
    }

    private companion object {
        const val CYCLES = 50
        const val REST_MS = 3_000L
        const val LATCH = 1
    }
}
