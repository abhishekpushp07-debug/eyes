package studio.app

import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import studio.engine.session.SessionStatus
import studio.script.model.pack.TitlePack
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
        var observation = BEFORE_FIRST
        lateinit var title: TitlePack
        var dark = true
        try {
            RuntimeEnvironment.setFontScale(scale)
            SlicePlayer(frames) { stage, root ->
                // A route can bypass the chat list or the transient banner. Audit either when mounted.
                if (stage in ADDITIONAL_LAYOUT) layoutStages.add(stage)
                audit.observe(stage, root, dark)
                if (scale != DEFAULT && ++observation in EDGE_FRAMES) root.reportBubbleEdges(observation, title)
                pictures?.observe(stage, root, dark)
            }.use { player ->
                title = player.episode.title
                val profile = title.manifest.phone
                dark = profile.dark
                player.playEpisodeOne { check(state.status == SessionStatus.EPISODE_ENDED) }
                audit.verify(profile.tokens)
            }
        } finally {
            RuntimeEnvironment.setFontScale(previous)
        }
        pictures?.finish()
    }

    private companion object {
        const val DEFAULT = 1f
        const val LARGE = 1.3f
        const val DOUBLE = 2f
        const val BEFORE_FIRST = 0
        const val FIRST_EDGE = 10
        const val SECOND_EDGE = 50
        const val THIRD_EDGE = 98
        val EDGE_FRAMES = setOf(FIRST_EDGE, SECOND_EDGE, THIRD_EDGE)
        val CRITICAL = setOf("lock", "conversation", "picker", "decision", "day")
        val ADDITIONAL_LAYOUT = setOf("chats", "notice")
    }
}
