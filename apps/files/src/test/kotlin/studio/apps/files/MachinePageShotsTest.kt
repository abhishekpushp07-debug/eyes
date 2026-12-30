package studio.apps.files

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.ui.Modifier
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.apps.files.doc.DocTemplates
import studio.apps.files.doc.TypedPage
import studio.apps.files.doc.typedPageView
import studio.script.model.story.TypeHabits
import studio.ui.kit.Studio
import studio.ui.kit.StudioTheme
import studio.ui.testkit.Shot
import studio.ui.testkit.ShotConfig

/** The same words out of four machines. Each has to be known from the others at reading size. */
@Suppress("MagicNumber") // Invented machines.
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
class MachinePageShotsTest {
    private val words =
        listOf(
            "The depot closes at six. Every parcel after that waits for the morning desk.",
            "Two boxes went to ████ on Monday. Nobody signed.",
            "The keeper keeps the key. The van came back empty.",
        )
    private val machines =
        listOf(
            TypeHabits(margin = 17, leading = 150, afterStop = 2, sinks = "e", numbers = "1)"),
            TypeHabits(margin = 9, leading = 150, afterStop = 1, sinks = "e", worn = "t", numbers = "1."),
            TypeHabits(margin = 9, leading = 100, afterStop = 2, worn = "a", numbers = "(1)"),
            TypeHabits(margin = 24, leading = 200, afterStop = 1),
        )

    @Test
    fun fourMachines() {
        Shot.capture("files-four-machines", ShotConfig.PhoneTall) {
            StudioTheme(dark = false, reduceMotion = true) {
                Column(Modifier.fillMaxSize().background(Studio.colors.surface0)) {
                    for (pair in machines.chunked(2)) {
                        Row(Modifier.fillMaxWidth()) {
                            for (habits in pair) {
                                val page = TypedPage(DocTemplates.resolve("typewriter"), words, habits = habits)
                                typedPageView(page, Studio.colors.paper, Studio.colors.onPaper, Modifier.weight(1f))
                            }
                        }
                    }
                }
            }
        }
    }
}
