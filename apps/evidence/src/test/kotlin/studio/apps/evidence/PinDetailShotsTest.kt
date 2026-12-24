package studio.apps.evidence

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.apps.evidence.card.PinThumbnail
import studio.apps.evidence.detail.DetailActions
import studio.apps.evidence.detail.PinDetail
import studio.apps.evidence.detail.PinDetailView
import studio.script.model.ir.AssetRef
import studio.ui.kit.Studio
import studio.ui.kit.StudioTheme
import studio.ui.testkit.Shot
import studio.ui.testkit.ShotConfig

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class PinDetailShotsTest {
    @Test
    fun messageImageHistoryAndPlayerActions() {
        val pin = sampleInventory(SINGLE).single().copy(description = "The north exit is closed after dusk.")
        val photo = pin.copy(source = pin.source.copy(thumbnail = "cover"))
        capture("text", PinDetail(pin, SAVED, emptyList(), null))
        capture("photo", PinDetail(photo, SAVED, emptyList(), null))
        capture("history", PinDetail(pin, SAVED, listOf("Station desk", "Library"), null))
        capture("mine", PinDetail(pin.copy(player = true), SAVED, emptyList(), null))
    }

    private fun capture(
        name: String,
        detail: PinDetail,
    ) {
        val image =
            detail.pin.source.thumbnail
                ?.let { PinThumbnail(AssetRef(it, "image", false), CardPhotos()) }
        val actions = DetailActions(back = {}, showSource = {}, remove = {}, rename = { true })
        val config = ShotConfig.PhoneSmall.copy(dark = image != null || detail.removable)
        Shot.capture("detail-$name", config) {
            StudioTheme(dark = config.dark) {
                Box(Modifier.fillMaxSize().background(Studio.colors.surface0)) {
                    PinDetailView(detail, actions, image)
                }
            }
        }
    }

    private companion object {
        const val SAVED = "Day one · 18:24"
    }
}

private const val SINGLE = 1
