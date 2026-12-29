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

/** What one open picture in space has in common, whether it holds an object or a place. All calls run on the UI thread. */
public interface SceneViewer : AutoCloseable {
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

    /** Degrees per second, where one width of the picture is half a turn. */
    public fun release(
        yawSpeed: Float,
        pitchSpeed: Float,
    )

    /** Below one the fingers move apart and the picture comes closer. */
    public fun zoom(factor: Float)

    public fun reset()

    public fun reduceMotion(reduce: Boolean)

    public fun allowance(level: Int)

    override fun close()
}

/** Positions and deltas use surface pixels from the top left. */
public interface Viewer3d : SceneViewer {
    public fun orbit(
        dx: Float,
        dy: Float,
    )

    public fun pan(
        dx: Float,
        dy: Float,
    )

    public suspend fun pick(
        x: Float,
        y: Float,
    ): RegionId?
}
