package studio.engine.night

import studio.engine.session.Intent
import kotlin.test.Test
import kotlin.test.assertEquals

/** His papers are shut while the phone is locked or in his pocket. A line that is laid then would be a line without them. */
internal class ShutNightTest {
    @Test
    fun theNightIsReadOnlyInAnOpenPhone() =
        Night().use { night ->
            fun isReadable() = night.timelines.isReadable(night.session, night.frame)
            night.tell(Intent.StartEpisode(night.pack.header.episode))
            assertEquals(true to false, night.frame.director.locked to isReadable(), "locked")
            night.tell(Intent.Unlock())
            assertEquals(true, isReadable(), "in his hand")
            val passed = night.frame
            night.tell(Intent.Pause)
            assertEquals(false, isReadable(), "in his pocket")
            night.tell(Intent.Resume)
            assertEquals(true, isReadable(), "in his hand again")
            assertEquals(false, night.timelines.isReadable(night.session, passed), "a picture that has passed")
        }
}
