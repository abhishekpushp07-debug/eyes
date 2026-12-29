package studio.render.scene3d.host

import studio.render.scene3d.filament.Probe

/** Capture once per viewer. A permit still requires thermal and memory admission. */
internal class Scene3dPolicy(
    private val versionCode: Long,
    saved: Failures?,
    probe: Probe,
    processDisabled: Boolean,
    liteTier: Boolean,
    lighterMode: Boolean,
    offForModel: Boolean,
    lastExitNativeCrash: Boolean,
    viewerOpenAtLastExit: Boolean,
) {
    /** Null means no failed starts, otherwise one or at least two for this build. */
    data class Failures(val versionCode: Long, val twice: Boolean)

    val history = saved?.takeIf { it.versionCode == versionCode }
    val liveAllowed = !processDisabled && !liteTier && !lighterMode && probe.refusal() == null &&
        !offForModel && history?.twice != true && !(lastExitNativeCrash && viewerOpenAtLastExit)

    /** Only the owning engine-start attempt may commit this proposal, once, on creation or load failure. */
    fun onStartFailure(): Failures? = if (liveAllowed) Failures(versionCode, twice = history != null) else history
}
