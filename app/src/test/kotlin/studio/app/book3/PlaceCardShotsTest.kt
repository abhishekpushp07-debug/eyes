package studio.app.book3

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.Modifier
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.apps.evidence.picker.ProofPin
import studio.surfaces.place.PlaceCard
import studio.ui.kit.Studio
import studio.ui.kit.StudioTheme
import studio.ui.testkit.Shot
import studio.ui.testkit.ShotConfig

/** Cards of pins as the chat draws them: two that lead into a room and one that is only a card. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class PlaceCardShotsTest {
    @Test
    fun aCardThatIsADoorBesideOneThatIsNone() {
        val names = listOf("The store room", "The store room and the loft above it, as it was scanned on Sunday")
        val screen = ShotConfig(ShotConfig.PhoneSmall.widthDp, HEIGHT)
        for (config in listOf(screen, screen.copy(dark = true), screen.copy(fontScale = ShotConfig.ACCESSIBLE_FONT))) {
            Shot.capture("place-card", config) {
                StudioTheme(dark = config.dark) {
                    Column(
                        Modifier.fillMaxSize().background(Studio.colors.surface0).padding(Studio.dimens.space12),
                        Arrangement.spacedBy(Studio.dimens.space8),
                    ) {
                        for (name in names) PlaceCard(name, {}) { ProofPin("P05", name, "Rae").Row() }
                        ProofPin("P06", "The book", "Rae").Row()
                    }
                }
            }
        }
    }

    private companion object {
        const val HEIGHT = 200
    }
}
