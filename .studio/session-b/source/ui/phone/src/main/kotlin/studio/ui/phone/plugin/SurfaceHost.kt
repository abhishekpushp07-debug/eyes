package studio.ui.phone.plugin

import androidx.compose.runtime.Stable

public enum class SurfaceStyle { Sheet, Full }

/** Indices and targets are interpreted only by the session adapter. */
@Stable
public interface SurfaceHost<in Target> {
    public fun submit(target: Target)

    public fun choose(optionIndex: Int)

    public fun dismiss()
}
