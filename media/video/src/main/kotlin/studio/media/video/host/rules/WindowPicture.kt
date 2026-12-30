package studio.media.video.host.rules

import android.view.Surface

/**
 * What stands in the window at this moment. While a seek is on its way the clock is ahead of the picture, and
 * [studio.media.video.api.ClipPlayback.live] stays true: whoever must not show an old picture compares the two.
 */
public interface WindowPicture {
    /** The frame that was last handed to the window. Null while the window shows nothing of this clip. */
    public val pictured: Int?

    /** Nothing when another window has taken the clip over before this one goes. */
    public fun detach(surface: Surface)
}
