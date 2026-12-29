package studio.apps.social.profile

import kotlinx.collections.immutable.persistentListOf
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.apps.social.ENGLISH
import studio.apps.social.HINDI
import studio.apps.social.SocialSamples
import studio.apps.social.feed.Change
import studio.apps.social.feed.FeedSamples
import studio.apps.social.feed.PostFace
import studio.apps.social.feed.Said
import studio.apps.social.feed.SmallPrint
import studio.apps.social.feed.Stamp
import studio.apps.social.longScreen
import studio.kernel.StoryDate
import kotlin.test.Test

/** Numeric literals are scenario inputs. */
@Suppress("MagicNumber")
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class ProfileShotsTest {
    private val ann = FeedSamples.ann
    private val about = About(ann, "Teaches the small ones.", posts = 41, followers = 212)
    private val table = Said("", FeedSamples.table)
    private val night = Said("", FeedSamples.night, "0:14")
    private val days =
        persistentListOf(
            post("tea", 14, table),
            post("gate", 14, night),
            post("gone", 14, Said("")),
            post("home", 13, Said("Home the whole evening. Tea, a book, nobody.")),
            post("curtains", 9, Said("New curtains.")),
            post("roof", 27, night, month = 2),
        )
    private val shelf =
        persistentListOf(
            KeptFace("tea", table, SmallPrint(edited = Change("23:52"), kept = true)),
            KeptFace("gone", Said("Never sleeping again."), SmallPrint(gone = Change("00:14", "Today"), kept = true)),
            KeptFace("roof", night),
        )

    @Test
    fun manyDaysAndAGap() {
        shoot("days", PersonPage(about, days))
        shoot("days-hindi", PersonPage(about, days), HINDI)
    }

    @Test
    fun nobody() = shoot("nobody", PersonPage(About(FeedSamples.mira)))

    @Test
    fun whatThePlayerKept() = shoot("kept", PersonPage(about, days, shelf))

    private fun post(
        id: String,
        day: Int,
        said: Said,
        month: Int = 3,
    ) = DatedPost(PostFace(id, Stamp("", "21:30"), ann, said), StoryDate(2030, month, day))

    private fun shoot(
        name: String,
        page: PersonPage,
        language: String = ENGLISH,
    ) = longScreen("social-page-$name", language) {
        ProfileScreen(page, PersonActs({}, {}, {}), { asset, modifier -> SocialSamples.Painted(asset, modifier) })
    }
}
