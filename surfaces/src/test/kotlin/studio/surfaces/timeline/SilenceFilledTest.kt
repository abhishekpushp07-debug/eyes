package studio.surfaces.timeline

import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.test.Test
import kotlin.test.assertEquals

/** He had marked forty bare minutes, was away, and comes back. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class SilenceFilledTest {
    @Test
    fun whatStandsWhollyInItIsToldToHim() = told("tea 21:20 @hall")

    @Test
    fun aStayThatReachesOverItsEndIsToldToHim() = told("tea 21:20-21:50 @hall")

    @Test
    fun aStayThatBeganBeforeItIsToldToHim() = told("tea 20:50-21:15 @hall")

    /** Somebody says that they were together all evening. */
    @Test
    fun aStayThatCoversAllOfItIsToldToHim() = told("tea 20:50-21:50 @hall")

    /** Of the same minute as one end: nothing stands between the two, so the silence is his as before. */
    @Test
    fun whatStandsAtItsVeryEndLeavesItInHisHand() {
        for (came in listOf("tea 21:00 @hall", "tea 21:40 @hall")) {
            val now = again(came)
            assertEquals(
                BARE,
                now.marks.silence
                    ?.quiet
                    ?.gap
                    ?.minutes,
                came,
            )
            assertEquals(null, now.filled(now.marks.holding), came)
        }
    }

    /** Perhaps it reaches into it. Nobody can say any more that nothing was there, and he is told by what. */
    @Test
    fun whatMayHaveReachedIntoAllOfItIsToldToHim() = told("tea 20:50 ~60 @hall")

    private fun told(came: String) {
        val now = again(came)
        assertEquals(BARE, now.filled(now.marks.holding), "nobody says that $came fell into his silence")
        assertEquals(
            listOf(came.substringBefore(' ')),
            now.marks.holding.things
                .map { it.note.words },
        )
    }

    private fun again(came: String): NightView {
        val before = NightView(night(LAMP, WAY))
        before.marks.touch(before.plan.rows().first { it is NightRow.Bare })
        val left = checkNotNull(before.hand(emptySet(), asList = null))
        return NightView(night(LAMP, came, WAY)).apply { restore(left) }
    }

    private companion object {
        const val LAMP = "lamp 21:00"
        const val WAY = "way 21:40"
        const val BARE = 40
    }
}
