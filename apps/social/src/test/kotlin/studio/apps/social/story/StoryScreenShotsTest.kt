package studio.apps.social.story

import androidx.compose.runtime.Composable
import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.persistentListOf
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.apps.social.ENGLISH
import studio.apps.social.HINDI
import studio.apps.social.SocialSamples
import studio.apps.social.longScreen
import studio.apps.social.spokenIn
import studio.apps.social.story.StorySamples.gone
import studio.apps.social.story.StorySamples.kept
import studio.apps.social.story.StorySamples.over
import studio.ui.testkit.Shot
import studio.ui.testkit.ShotConfig
import studio.ui.testkit.matrix
import kotlin.test.Test

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class StoryScreenShotsTest {
    private val ann = StorySamples.ann

    @Test
    fun aPictureWithWatchers() = shoot("picture", StorySamples.up)

    @Test
    fun wordsOnly() = shoot("words", persistentListOf(StorySamples.mira))

    @Test
    fun aCommentUnderIt() {
        val said = StorySamples.mira.copy(comments = persistentListOf(StorySamples.note))
        longScreen("social-story-comment") { Sample(persistentListOf(said)) }
    }

    @Test
    fun theLastHour() = shoot("last", persistentListOf(StorySamples.ben, ann))

    @Test
    fun keptAndKeptAfterItsEnd() {
        shoot("kept", persistentListOf(ann.kept()))
        val over = ann.over()
        val hindi =
            over.copy(
                by = over.by.copy(minute = "कल रात, 23:40"),
                life = over.life.copy(until = "आज सुबह, 08:10"),
            )
        shoot("kept-ended", persistentListOf(hindi.copy(watched = persistentListOf())), HINDI)
    }

    private fun shoot(
        name: String,
        stories: PersistentList<StoryFace>,
        language: String = ENGLISH,
    ) {
        Shot.matrix(
            "social-story-$name",
            scales = listOf(NORMAL, ShotConfig.ACCESSIBLE_FONT),
            devices = listOf(ShotConfig.PhoneSmall, ShotConfig.PhoneTall),
        ) { spokenIn(language) { Sample(stories) } }
    }

    @Composable
    private fun Sample(stories: PersistentList<StoryFace>) {
        val acts = StoryActs({}, {}, {})
        StoryScreen(stories, stories.first().id, acts, { asset, modifier -> SocialSamples.Painted(asset, modifier) })
    }

    private companion object {
        const val NORMAL = 1f
    }
}
