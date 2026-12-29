package studio.ui.phone.envelope

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.engine.query.CaseFile
import studio.script.model.Words
import studio.ui.kit.LocalStudioLexicon
import studio.ui.kit.Studio
import studio.ui.testkit.Shot
import studio.ui.testkit.ShotConfig
import studio.ui.testkit.matrix

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class ClosedShotsTest {
    @Test
    fun itWaitsAtTheFootOfTheConversation() = look("waits", hint = false)

    @Test
    fun oneWordComesWhenHeDoesNotTouchIt() = look("hint", hint = true)

    private fun look(
        name: String,
        hint: Boolean,
    ) {
        for ((language, scale) in listOf("en" to NORMAL, "hi" to ShotConfig.ACCESSIBLE_FONT)) {
            Shot.matrix("envelope-$name-$language", scales = listOf(scale), devices = listOf(ShotConfig.PhoneSmall)) {
                CompositionLocalProvider(LocalStudioLexicon provides Words.of(language)) {
                    Box(Modifier.fillMaxSize().background(Studio.colors.surface0), Alignment.BottomCenter) {
                        ClosedEnvelope(CaseFile.Envelope("a", DAY, null).day(), hint) {}
                    }
                }
            }
        }
    }

    private companion object {
        const val NORMAL = 1f
        const val DAY = 4
    }
}
