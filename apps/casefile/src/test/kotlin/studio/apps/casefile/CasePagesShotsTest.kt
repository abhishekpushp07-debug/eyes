package studio.apps.casefile

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.Composable
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.kernel.AppId
import studio.kernel.ThreadId
import studio.ui.phone.plugin.AppRoute

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class CasePagesShotsTest {
    private val file = PagesSample.file
    private val hands = LeafHands()

    @Test
    fun oneExhibit() =
        EveningSample.look("page-exhibit") {
            val from = AppRoute(AppId("chat"), ThreadId("olm"))
            ExhibitPage(
                file,
                file.exhibits.first(),
                hands,
                from,
            ) { Photograph(PagesSample.picture, EveningSample.pictures) }
        }

    /** Nobody gave it to him, it has proved nothing yet, and its evening is over. */
    @Test
    fun oneExhibitOfAnEarlierEvening() =
        EveningSample.look("page-earlier") {
            ExhibitPage(file, file.exhibits.last(), hands, null)
        }

    @Test
    fun oneFact() = EveningSample.look("page-fact") { FactPage(file, PagesSample.fact, hands) }

    @Test
    fun aWordIsFound() = search("found", "lamp")

    @Test
    fun nothingIsFound() = search("nothing", "lantern")

    private fun search(
        name: String,
        words: String,
    ) = EveningSample.look("page-$name") { Search(words) }

    @Composable
    private fun Search(words: String) = SearchPage(CaseSearch(file), SearchPlace(TextFieldState(words)), hands)
}
