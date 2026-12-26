package studio.app

import android.os.Looper
import android.view.View
import android.view.ViewGroup
import androidx.compose.runtime.BroadcastFrameClock
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.InternalComposeUiApi
import androidx.compose.ui.platform.ViewRootForTest
import androidx.compose.ui.platform.WindowRecomposerFactory
import androidx.compose.ui.platform.WindowRecomposerPolicy
import androidx.compose.ui.platform.createLifecycleAwareWindowRecomposer
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import org.junit.rules.TestRule
import org.junit.runner.Description
import org.junit.runners.model.Statement
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import studio.engine.session.PackSource
import studio.platform.AssetPackSource
import studio.testkit.TestDispatchers
import java.time.Duration
import java.util.concurrent.ConcurrentLinkedQueue
import kotlin.test.assertTrue

/** The activity, session, and save worker share one queue. Compose frames remain lifecycle-aware. */
internal open class FrameApp : StudioApp() {
    val tasks = TestDispatchers()

    override fun createGraph(): AppGraph = TestGraph(tasks, source()).graph

    // Robolectric runs the virtual scheduler on its main looper. Real APK reads still need a worker.
    protected open fun source(): PackSource =
        AssetPackSource(this, tasks.dispatchers.copy(io = Dispatchers.IO), release = false)
}

/** Each Robolectric test starts with a fresh frame source, including when several tests share a JVM. */
@OptIn(InternalComposeUiApi::class, ExperimentalCoroutinesApi::class)
internal class ActivityFrames : TestRule {
    private val clock = BroadcastFrameClock()
    private val failures = ConcurrentLinkedQueue<Throwable>()
    private val handler =
        CoroutineExceptionHandler { _, failure ->
            if (failure !is CancellationException) failures.add(failure)
        }
    private val scheduler get() = (RuntimeEnvironment.getApplication() as FrameApp).tasks.scheduler

    override fun apply(
        base: Statement,
        description: Description,
    ): Statement =
        object : Statement() {
            override fun evaluate() {
                val factory =
                    WindowRecomposerFactory { root ->
                        root.createLifecycleAwareWindowRecomposer(Dispatchers.Main.immediate + clock + handler)
                    }
                val result = runCatching { WindowRecomposerPolicy.withFactory(factory) { base.evaluate() } }
                runCatching { scheduler.runCurrent() }.onFailure { failures.add(it) }
                reportFailure(result.exceptionOrNull())
            }
        }

    private fun reportFailure(primary: Throwable?) {
        val cause = primary ?: failures.poll() ?: return
        while (true) {
            val next = failures.poll() ?: break
            if (next !== cause && cause.suppressed.none { it === next }) cause.addSuppressed(next)
        }
        throw cause
    }

    // An expected exception in a test must never consume an uncaught effect failure.
    private fun checkEffects() {
        failures.peek()?.let { throw it }
    }

    fun step() {
        checkEffects()
        val main = shadowOf(Looper.getMainLooper())
        val tasks = scheduler
        tasks.advanceTimeBy(FRAME_MS)
        tasks.runCurrent()
        main.idleFor(frame)
        Snapshot.sendApplyNotifications()
        clock.sendFrame(Duration.ofMillis(tasks.currentTime).toNanos())
        tasks.runCurrent()
        Snapshot.sendApplyNotifications()
        main.idle()
        checkEffects()
    }

    private companion object {
        const val FRAME_MS = 16L
        val frame: Duration = Duration.ofMillis(FRAME_MS)
    }
}

internal fun StudioActivity.nodes(): Sequence<SemanticsNode> =
    window.decorView
        .composeRoot()
        ?.semanticsOwner
        ?.rootSemanticsNode
        ?.walk() ?: emptySequence()

internal fun StudioActivity.shows(text: String): Boolean = nodes().any { it.hasText(text) }

internal fun StudioActivity.tap(text: String) {
    val action =
        nodes()
            .filter { it.hasText(text) }
            .firstNotNullOf { it.config.getOrNull(SemanticsActions.OnClick)?.action }
    assertTrue(action())
}

internal fun SemanticsNode.hasText(text: String): Boolean =
    config.getOrNull(SemanticsProperties.Text).orEmpty().any { it.text == text }

private fun SemanticsNode.walk(): Sequence<SemanticsNode> =
    sequence {
        yield(this@walk)
        for (child in children) yieldAll(child.walk())
    }

private fun View.composeRoot(): ViewRootForTest? =
    when (this) {
        is ViewRootForTest -> this
        is ViewGroup -> (FIRST until childCount).firstNotNullOfOrNull { getChildAt(it).composeRoot() }
        else -> null
    }

private const val FIRST = 0
