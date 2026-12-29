package studio.apps.social.feed

import androidx.compose.runtime.Composable
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toPersistentList
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.apps.social.ENGLISH
import studio.apps.social.HINDI
import studio.apps.social.SocialSamples
import studio.apps.social.longScreen
import studio.apps.social.spokenIn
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

    @Test
    fun aDayWithEverythingInIt() {
        cut("mixed", FeedFace("Square", posts, SocialSamples.ending))
        cut("rail", FeedFace("Square", older))
        cut("hindi", FeedFace("चौक", FeedSamples.hindi, SocialSamples.ending), HINDI)
    }

    @Test
    fun onePostAndNobody() {
        shoot("one", FeedFace("Square", persistentListOf(posts.first())))
        shoot("empty", FeedFace("Square", persistentListOf()))
    }

    private fun shoot(
        name: String,
        feed: FeedFace,
    ) {
        Shot.matrix("social-feed-$name", scales = scales, devices = devices) {
            spokenIn(ENGLISH) { Sample(feed) }
        }
    }

    private fun cut(
        name: String,
        feed: FeedFace,
        language: String = ENGLISH,
    ) = longScreen("social-feed-$name", language) { Sample(feed) }

    @Composable
    private fun Sample(feed: FeedFace) {
        FeedScreen(feed, FeedSamples.acts, { asset, modifier -> SocialSamples.Painted(asset, modifier) })
    }

    private companion object {
        const val NORMAL = 1f
    }
}
