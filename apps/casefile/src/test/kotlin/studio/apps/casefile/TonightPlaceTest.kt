package studio.apps.casefile

import android.os.Looper
import android.view.View.MeasureSpec
import androidx.activity.ComponentActivity
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.platform.ComposeView
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import studio.ui.kit.StudioTheme
import studio.ui.testkit.ShotConfig
import kotlin.test.assertEquals

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class TonightPlaceTest {
    @Test
    fun aNewDayAndALongerOneMoveNothingUnderHisEyes() {
        val state = CaseFileState()
        state.show(EveningSample.file(days = SOME))
        val list = state.page.value.at(Place("7 Mar 2028", OFFSET))
        Robolectric.buildActivity(ComponentActivity::class.java).setup().use { owner ->
            val screen = ComposeView(owner.get())
            owner.get().setContentView(screen)
            screen.setContent {
                StudioTheme(dark = true, reduceMotion = true) {
                    TonightPage(state.page.collectAsState().value, PageHands(), EveningSample.pictures, list)
                }
            }
            screen.settle()
            assertEquals(Place("7 Mar 2028", OFFSET), list.now())
            state.show(EveningSample.file())
            screen.settle()
            assertEquals(Place("7 Mar 2028", OFFSET), list.now())
        }
    }

    private fun LazyListState.now() =
        Place(layoutInfo.visibleItemsInfo.first().key as String, firstVisibleItemScrollOffset)

    private fun ComposeView.settle() {
        repeat(FRAMES) {
            shadowOf(Looper.getMainLooper()).idle()
            measure(exactly(ShotConfig.PhoneSmall.widthDp), exactly(HEIGHT))
            layout(EveningSample.NONE, EveningSample.NONE, measuredWidth, measuredHeight)
        }
    }

    private fun exactly(size: Int) = MeasureSpec.makeMeasureSpec(size, MeasureSpec.EXACTLY)

    private companion object {
        const val SOME = 9
        const val OFFSET = 5
        const val FRAMES = 3

        /** Low enough that the days below fill it. */
        const val HEIGHT = 320
    }
}
