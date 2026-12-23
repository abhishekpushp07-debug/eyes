package studio.ui.phone.plugin

public enum class SurfaceStyle { Sheet, Full }

/** Indices and targets are interpreted only by the session adapter. */
public interface SurfaceHost<in Target> {
    public fun submit(target: Target)

    public fun choose(optionIndex: Int)

    public fun dismiss()
}
