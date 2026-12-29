package studio.apps.evidence.clip

import studio.media.video.api.ClipPlayback

// Borrow the viewer's playback. The host sends one immediate tick and then repeat ticks.
internal class StepControls(private val playback: ClipPlayback) {
    private var direction = 0

    fun hold(forward: Boolean) {
        direction = if (forward) 1 else -1
    }

    fun tick() {
        if (direction != 0) playback.step(direction)
    }

    fun release() {
        direction = 0
    }

    fun seek(frame: Int) {
        release()
        playback.pause()
        playback.seekTo(frame)
    }

    // Completed hundredths for display only. Never convert this label back into a seek.
    fun hundredths(frame: Int, fps: Int): Long = if (frame >= 0 && fps > 0) frame * 100L / fps else 0L
}
