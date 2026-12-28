package studio.media.video.api

public interface VideoEngine {
    public fun open(clip: ClipRef): ClipPlayback
}
