package studio.render.scene3d.api

import android.view.Surface
import kotlinx.coroutines.flow.StateFlow
import studio.kernel.AssetId

public sealed interface ViewerState {
    public data class Loading(
        val progress: Float,
    ) : ViewerState

    /** The first rendered frame is ready for the transition from the opening still. */
    public data object Showing : ViewerState

    public data class Failed(
        val asset: AssetId,
        val reason: String,
    ) : ViewerState
}

/** Positions and deltas use surface pixels from the top left. Angular velocities use degrees per second. */
public interface Viewer3d : AutoCloseable {
    public val state: StateFlow<ViewerState>
    public val width: Int
    public val height: Int
    public val frameCount: Long
    public val renderScale: StateFlow<Double>

    public fun attach(
        surface: Surface,
        width: Int,
        height: Int,
    )

    public fun detach()

    public fun visible(visible: Boolean)

    public fun orbit(
        dx: Float,
        dy: Float,
    )

    public fun release(
        yawSpeed: Float,
        pitchSpeed: Float,
    )

    public fun zoom(factor: Float)

    public fun pan(
        dx: Float,
        dy: Float,
    )

    public fun reset()

    public fun reduceMotion(reduce: Boolean)

    public fun allowance(level: Int)

    public suspend fun pick(
        x: Float,
        y: Float,
    ): RegionId?

    override fun close()
}
