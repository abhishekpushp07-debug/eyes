package studio.apps.chat

import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import kotlinx.collections.immutable.toPersistentList
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.apps.chat.composer.ReplyOption
import studio.apps.chat.composer.replyChips
import studio.script.model.LexKeys
import studio.script.model.Lexicons
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
class LocalizedReplyChipsTest {
    @Test
    fun announcesTranslatedSingularAndCountFirstPluralWithoutChangingTheChoices() {
        val spanish =
            Lexicons.layered(
                mapOf(
                    LexKeys.LIVE_TRAY_ONE to "Una respuesta disponible",
                    LexKeys.LIVE_TRAY_COUNT to "{count} opciones para responder",
                    LexKeys.LIVE_DISABLED to "Ya elegida",
                ),
            )
        assertTrue(spanish.warnings.isEmpty())
        val words = mutableStateOf(Lexicons.defaults)
        val one = listOf(ReplyOption("Sí", "Sí"))
        val options = mutableStateOf(one)
        val style = sampleComposer(false)
        withConversation(content = {
            Box { replyChips(options.value.toPersistentList(), style, words.value) {} }
        }) { view ->
            view.assertTray("Choose a reply, 1 option")
            options.value = one + ReplyOption("No", "No", false)
            view.layoutChat()
            view.assertTray("Choose a reply, 2 options", "No, Already said")
            words.value = spanish.value
            view.layoutChat()
            view.assertTray("2 opciones para responder", "No, Ya elegida")
            options.value = one
            view.layoutChat()
            view.assertTray("Una respuesta disponible")
        }
    }

    private fun ComposeView.assertTray(
        title: String,
        disabled: String? = null,
    ) {
        val nodes = chatNodes()
        val collection = nodes.single { it.config.getOrNull(SemanticsProperties.CollectionInfo) != null }
        assertEquals(title, collection.chatLabel())
        assertTrue(nodes.any { it.chatLabel() == "Sí" })
        val inactive = nodes.filter { it.config.getOrNull(SemanticsProperties.Disabled) != null }
        assertEquals(listOfNotNull(disabled), inactive.map { it.chatLabel() })
    }
}
