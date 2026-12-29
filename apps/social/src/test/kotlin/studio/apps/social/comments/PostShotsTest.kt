package studio.apps.social.comments

import kotlinx.collections.immutable.persistentListOf
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.apps.social.ENGLISH
import studio.apps.social.HINDI
import studio.apps.social.SocialSamples
import studio.apps.social.feed.Change
import studio.apps.social.feed.Said
import studio.apps.social.feed.SmallPrint
import studio.apps.social.feed.Stamp
import studio.apps.social.longScreen
import kotlin.test.Test

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class PostShotsTest {
    private val post = PostSamples.post
    private val short =
        post.copy(
            stamp = Stamp("कल", "23:47"),
            said = post.said.copy(picture = null),
            print = post.print.copy(kept = true),
        )

    @Test
    fun withItsComments() {
        shoot("comments", PostPage(post, PostSamples.talk("Today"), Take.KEEP))
        shoot("comments-hindi", PostPage(short, PostSamples.talk("आज"), Take.GIVE_BACK), HINDI)
    }

    @Test
    fun takenDownWithWhatWasSaidUnderIt() {
        val print = SmallPrint(gone = Change("00:14", "Today"))
        shoot("gone", PostPage(post.copy(said = Said(""), print = print), persistentListOf()))
    }

    private fun shoot(
        name: String,
        page: PostPage,
        language: String = ENGLISH,
    ) = longScreen("social-post-$name", language) {
        PostScreen(page, PostActs({}, {}, {}), { asset, modifier -> SocialSamples.Painted(asset, modifier) })
    }
}
