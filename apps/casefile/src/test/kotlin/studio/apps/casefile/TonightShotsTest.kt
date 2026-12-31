package studio.apps.casefile

import kotlinx.collections.immutable.toPersistentList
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

    /** A small face beside a day is the one he suspected then. One of them has no picture and no name. */
    @Test
    fun nightsBesideTheirDays() = look("tonight-nights", EveningSample.suspected(few))

    /** The two evenings and one between them, so that the glass holds them whole. */
    private val few =
        EveningSample.file(open = EveningSample.NONE).run {
            copy(days = days.filter { it.number in listOf(FOUR, FIVE, EIGHT) }.toPersistentList())
        }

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

    private companion object {
        const val FOUR = 4
        const val FIVE = 5
        const val EIGHT = 8
    }
}
