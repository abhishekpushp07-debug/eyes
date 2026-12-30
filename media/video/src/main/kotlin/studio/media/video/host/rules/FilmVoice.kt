package studio.media.video.host.rules

/** The title's one voice, borrowed while a film is heard, so that a film and a voice note never speak together. */
public interface FilmVoice {
    /**
     * False when nothing may speak now: the film runs on without sound and asks again. [pause] comes when a note, a call or another
     * film takes the voice back, [volume] whenever the level changes.
     */
    public fun take(
        pause: () -> Unit,
        volume: (Float) -> Unit,
    ): Boolean

    public fun give()
}
