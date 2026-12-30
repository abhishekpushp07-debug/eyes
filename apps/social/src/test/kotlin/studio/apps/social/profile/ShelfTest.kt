package studio.apps.social.profile

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.getOrNull
import kotlinx.collections.immutable.persistentListOf
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.apps.social.feed.Said
import studio.apps.social.node
import studio.apps.social.onScreen
import studio.apps.social.press
import studio.apps.social.rememberWords
import studio.apps.social.spokenIn
import studio.ui.kit.StudioTheme
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class ShelfTest {
    private val stands = KeptFace("tea", Said("Tea on the stairs."))
    private val nowhere = KeptFace("alone", Said("Alone?"), leads = false)
    private val opened = mutableListOf<String>()

    /** The comment of a post that is gone is still his, but there is no page to go to. */
    @Test
    fun whatStandsNowhereIsReadOutAndIsNoButton() =
        onScreen({
            StudioTheme {
                spokenIn(
                    "en",
                ) { Shelf(persistentListOf(stands, nowhere), rememberWords(), { _, _ -> }, { opened += it }) }
            }
        }) {
            advance(SETTLE)
            press("Tea on the stairs. Kept")
            assertEquals(listOf("tea"), opened)
            assertNull(node("Alone? Kept").config.getOrNull(SemanticsActions.OnClick))
        }

    private companion object {
        const val SETTLE = 64L
    }
}
