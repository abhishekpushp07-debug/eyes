package studio.app

import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import studio.engine.session.SessionStatus
import studio.ui.testkit.audit.JourneyAudit

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK], application = FrameApp::class, qualifiers = "w412dp-h915dp-mdpi")
internal class A11yAuditTest {
    @get:Rule val frames = ActivityFrames()

    @Test
    fun episodeOnePicturesAndLabels() = inspect(DEFAULT)

    @Test
    fun largeText() = inspect(LARGE)

    @Test
    fun doubleText() = inspect(DOUBLE)

    private fun inspect(scale: Float) {
        val previous = RuntimeEnvironment.getFontScale()
        val pictures = if (scale == DEFAULT) EpisodePictures() else null
        val layoutStages = CRITICAL.toMutableSet()
        val audit = JourneyAudit(layoutStages, scale)
        var dark = true
        try {
            RuntimeEnvironment.setFontScale(scale)
            SlicePlayer(frames) { stage, root ->
                // A route can bypass the chat list or the transient banner. Audit either when mounted.
                if (stage in ADDITIONAL_LAYOUT) layoutStages.add(stage)
                audit.observe(stage, root, dark)
                pictures?.observe(stage, root, dark)
            }.use { player ->
                val profile = player.episode.title.manifest.phone
                dark = profile.dark
                player.playEpisodeOne { check(state.status == SessionStatus.EPISODE_ENDED) }
                audit.verify(profile.tokens)
                pictures?.finish()
            }
        } finally {
            RuntimeEnvironment.setFontScale(previous)
        }
    }

    private companion object {
        const val DEFAULT = 1f
        const val LARGE = 1.3f
        const val DOUBLE = 2f
        val CRITICAL = setOf("lock", "conversation", "picker", "decision", "day")
        val ADDITIONAL_LAYOUT = setOf("chats", "notice")
    }
}
