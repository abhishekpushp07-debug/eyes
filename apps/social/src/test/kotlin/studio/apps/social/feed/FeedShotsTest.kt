package studio.apps.social.feed

import androidx.compose.runtime.Composable
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toPersistentList
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.apps.social.SampleWords
import studio.apps.social.SocialSamples
import studio.apps.social.spokenIn
import studio.ui.kit.StudioTheme
import studio.ui.testkit.Shot
import studio.ui.testkit.ShotConfig
import studio.ui.testkit.matrix
import kotlin.test.Test

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class FeedShotsTest {
    private val posts = FeedSamples.posts
    private val older = (posts - posts.first()).toPersistentList()
    private val scales = listOf(NORMAL, ShotConfig.ACCESSIBLE_FONT)
    private val devices = listOf(ShotConfig.PhoneSmall, ShotConfig.PhoneTall)

    /** A long list is cut off by the lower edge, so the audit of touch targets cannot look at it. */
    @Test
    fun aDayWithEverythingInIt() {
        for (config in devices.flatMap(::faces)) {
            cut("mixed", config, FeedFace("Square", posts, SocialSamples.ending))
            cut("rail", config, FeedFace("Square", older))
            cut("hindi", config, FeedFace("चौक", FeedSamples.hindi, SocialSamples.ending), SampleWords.hindi)
        }
    }

    @Test
    fun onePostAndNobody() {
        shoot("one", FeedFace("Square", persistentListOf(posts.first())))
        shoot("empty", FeedFace("Square", persistentListOf()))
    }

    private fun faces(device: ShotConfig): List<ShotConfig> =
        listOf(true, false).flatMap { dark -> scales.map { device.copy(dark = dark, fontScale = it) } }

    private fun shoot(
        name: String,
        feed: FeedFace,
    ) {
        Shot.matrix("social-feed-$name", scales = scales, devices = devices) {
            spokenIn(SampleWords.english) { Sample(feed) }
        }
    }

    private fun cut(
        name: String,
        config: ShotConfig,
        feed: FeedFace,
        words: Map<String, String> = SampleWords.english,
    ) {
        Shot.capture("social-feed-$name", config) {
            StudioTheme(dark = config.dark) { spokenIn(words) { Sample(feed) } }
        }
    }

    @Composable
    private fun Sample(feed: FeedFace) {
        FeedScreen(feed, FeedSamples.acts, { asset, modifier -> SocialSamples.Painted(asset, modifier) })
    }

    private companion object {
        const val NORMAL = 1f
    }
}
