package studio.app.walk

import org.robolectric.ParameterizedRobolectricTestRunner.Parameters

internal class EpisodeEightWalkTest(
    walk: WalkOrder.Walk?,
) : StoryEvening(walk) {
    internal companion object {
        private const val EVENING = 8

        @JvmStatic
        @Parameters(name = "{0}")
        fun walks(): List<WalkOrder.Walk?> = walks(EVENING)
    }
}
