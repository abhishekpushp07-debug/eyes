package studio.apps.chat

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.unit.dp
import kotlinx.collections.immutable.persistentListOf
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.apps.chat.media.ImagePoint
import studio.apps.chat.media.PictureRegion
import studio.apps.chat.media.RegionShape
import studio.apps.chat.media.photoDescription
import studio.apps.chat.media.regionChoices
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
class MediaA11yCompositionTest {
    @Test
    fun descriptionAndOnlyTheActiveLabeledChoiceAppearInTheSemanticsTree() {
        val region = PictureRegion("selected", RegionShape.Circle(ImagePoint.Origin, RADIUS), "First detail")
        val named = persistentListOf(region, region.copy(id = "hidden", altLabel = null))
        val taps = mutableListOf<String>()
        withConversation(content = {
            Column {
                Box(Modifier.size(SIDE.dp).photoDescription(null, "Sender", "12.30"))
                Box(Modifier.size(SIDE.dp).photoDescription("Image label", "Sender", "12.30"))
                regionChoices(named, taps::add)
                regionChoices(persistentListOf(region.copy(altLabel = "Inactive")), null)
            }
        }) { view ->
            val labels = view.mediaLabels()
            assertTrue("Photo from Sender, 12.30" in labels)
            assertTrue("Image label" in labels)
            assertTrue("First detail" in labels)
            assertFalse("Inactive" in labels)
            assertFalse("hidden" in labels)
            val action = view.mediaNodes().firstNotNullOf { it.config.getOrNull(SemanticsActions.OnClick)?.action }
            assertTrue(action())
            assertEquals(listOf("selected"), taps)
        }
    }

    private companion object {
        const val RADIUS = 0.25f
        const val SIDE = 48
    }
}
