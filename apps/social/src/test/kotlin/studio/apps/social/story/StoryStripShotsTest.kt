package studio.apps.social.story

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import kotlinx.collections.immutable.PersistentList
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.apps.social.ENGLISH
import studio.apps.social.SocialSamples
import studio.apps.social.SocialWords
import studio.apps.social.feed.FeedSamples
import studio.script.model.Words
import studio.ui.kit.Studio
import studio.ui.kit.StudioTheme
import studio.ui.testkit.Shot
import studio.ui.testkit.ShotConfig
import studio.ui.testkit.matrix
import kotlin.test.Test

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class StoryStripShotsTest {
    @Test
    fun everyAgeOfAStory() {
        Shot.matrix("social-strip", scales = listOf(NORMAL, ShotConfig.ACCESSIBLE_FONT)) { Ages() }
    }

    @Test
    fun withoutMotionItIsTheSamePicture() {
        Shot.capture("social-strip-still") { StudioTheme(dark = false, reduceMotion = true) { Ages() } }
    }

    @Test
    fun aSeenStoryIsThickAgainInItsLastHour() {
        for (config in listOf(ShotConfig.PhoneTall, ShotConfig.PhoneSmall)) {
            Shot.capture("social-strip-last", config) {
                StudioTheme(dark = config.dark) { Strips(listOf(SocialSamples.short)) }
            }
        }
    }

    @Composable
    private fun Ages() = Strips(listOf(SocialSamples.lasting, SocialSamples.ending, SocialSamples.held))

    @Composable
    private fun Strips(strips: List<PersistentList<StoryCard>>) {
        val words = remember { SocialWords(Words.of(ENGLISH)) }
        val size = Studio.dimens
        Column(
            Modifier.fillMaxSize().background(Studio.colors.surface0).padding(vertical = size.space16),
            Arrangement.spacedBy(size.space16),
        ) {
            for (cards in strips) {
                StoryStrip(
                    StripFace(cards),
                    words,
                    { asset, modifier -> SocialSamples.Painted(asset, modifier) },
                    FeedSamples.acts,
                )
            }
        }
    }

    private companion object {
        const val NORMAL = 1f
    }
}
