package studio.apps.social

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import kotlinx.collections.immutable.toPersistentList
import studio.apps.social.feed.FeedActs
import studio.apps.social.feed.FeedFace
import studio.apps.social.feed.FeedScreen
import studio.apps.social.feed.Person
import studio.apps.social.feed.Picture
import studio.apps.social.feed.PostFace
import studio.apps.social.feed.Said
import studio.apps.social.feed.SmallPrint
import studio.apps.social.feed.Stamp
import studio.kernel.AssetId
import studio.ui.kit.Studio
import studio.ui.kit.StudioTheme

private const val POSTS = 200
private const val MIDDLE = 100
private const val LIST_ID = "social_feed"

/** Two hundred posts of ten days, every third with a picture and some long ones. Synthetic, as in the conversation that is measured. */
@Suppress("MagicNumber")
private fun posts() =
    List(POSTS) { id ->
        PostFace(
            id = "$id",
            stamp = Stamp("Day ${10 - id / 20}", "${(19 - id % 20).toString().padStart(2, '0')}:05"),
            from = Person("${id % 7}", "Person ${id % 7}"),
            said =
                Said(
                    "Post $id. " + "The last boat is always the best one. ".repeat(id % 5),
                    Picture(AssetId("photo"), 1.4f, "A photo").takeIf { id % 3 == 0 },
                ),
            print = SmallPrint(id % 40L, id % 4),
        )
    }

/** Starts in the middle, so that ten flings have room. Measured with `tools/device/bench-chat.sh`. */
@Composable
public fun BenchmarkFeed() {
    StudioTheme {
        val app = LocalContext.current.packageName
        val feed = remember { FeedFace("Square", posts().toPersistentList()) }
        Box(Modifier.fillMaxSize().semantics { testTagsAsResourceId = true }) {
            FeedScreen(
                feed,
                remember { FeedActs({}, {}, {}) },
                { _, place -> Box(place.background(Studio.colors.surface2)) },
                Modifier.testTag("$app:id/$LIST_ID"),
                rememberLazyListState(MIDDLE),
            )
        }
    }
}
