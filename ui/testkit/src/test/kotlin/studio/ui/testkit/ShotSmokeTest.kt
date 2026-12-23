package studio.ui.testkit

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.text.BasicText
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
class ShotSmokeTest {
    @Test
    fun rendersStudio() {
        Shot.capture("studio") {
            Box(Modifier.fillMaxSize().background(Color.White), contentAlignment = Alignment.Center) {
                BasicText("Studio")
            }
        }
    }
}
