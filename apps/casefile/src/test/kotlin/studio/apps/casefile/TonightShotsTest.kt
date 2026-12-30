package studio.apps.casefile

import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.engine.query.CaseFile

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class TonightShotsTest {
    @Test
    fun firstEvening() = look("tonight-first", EveningSample.file(EveningSample.ONE, EveningSample.ONE))

    @Test
    fun tenthEvening() = look("tonight-tenth", EveningSample.file())

    @Test
    fun oneFaceChosen() = look("tonight-face", EveningSample.file()) { choose(EveningSample.olm) }

    @Test
    fun nothingOpen() = look("tonight-quiet", EveningSample.file(EveningSample.SOME, EveningSample.NONE))

    private fun look(
        name: String,
        file: CaseFile,
        then: CaseFileState.() -> Unit = {},
    ) {
        val state = CaseFileState()
        state.show(file)
        state.then()
        EveningSample.look(name) { TonightPage(state.page.value, PageHands(), EveningSample.pictures) }
    }
}
