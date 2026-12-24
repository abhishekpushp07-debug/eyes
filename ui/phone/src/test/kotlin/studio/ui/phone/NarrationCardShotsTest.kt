package studio.ui.phone

import androidx.compose.foundation.layout.Column
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import kotlinx.collections.immutable.toPersistentList
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.ui.phone.scene.narrationCard
import studio.ui.phone.scene.playerActionLine
import kotlin.test.Test
import kotlin.test.assertEquals

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class NarrationCardShotsTest {
    @Test
    fun preservesBeatOrderAndQuotedText() {
        val beats = listOf("First", "“Second”")
        withShell({
            Column {
                narrationCard(beats.toPersistentList(), TextStyle.Default, Color.White, Color.Gray)
                playerActionLine("Done", TextStyle.Default)
            }
        }) { view ->
            assertEquals(beats + "Done", view.shellText())
        }
    }
}
