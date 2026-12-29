package look

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import studio.ui.kit.Studio
import studio.ui.kit.components.PrimaryButton
import studio.ui.kit.components.QuietButton
import studio.ui.kit.components.SecondaryButton
import studio.ui.kit.components.Text
import kotlin.test.Test

class KitLook {
    @Test
    fun pictures() =
        sheet(
            "kit",
            listOf(true, false).flatMap { dark ->
                listOf(1f, 1.5f).map { font ->
                    picture(Phone(dark, font, height = 320)) {
                        Column(Modifier.padding(16.dp), Arrangement.spacedBy(8.dp)) {
                            Text("Latin, देवनागरी", style = Studio.type.title)
                            Text("A line of body text", color = Studio.colors.onSurfaceMedium)
                            PrimaryButton("Primary", {})
                            SecondaryButton("Secondary", {})
                            QuietButton("Quiet", {})
                        }
                    }
                }
            },
        )
}
