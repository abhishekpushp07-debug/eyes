package studio.app

import androidx.activity.ComponentActivity
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.platform.ComposeView
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import studio.kernel.AssetId
import studio.kernel.ContactId
import studio.kernel.PhoneId
import studio.script.model.PhoneProfile
import studio.script.model.story.Device
import studio.script.model.story.PhonesTable
import studio.ui.kit.StudioTheme
import studio.ui.phone.shell.PhoneSet
import kotlin.test.assertNotNull

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK], application = FrameApp::class)
internal class PhoneSetsTest {
    @get:Rule val frames = ActivityFrames()

    @Test
    fun eachPhoneHasItsOwnNoticesAndTheWallOfTheTitleIsNotReadTwice() {
        val installed = TestPacks().installed(MINI_ID)
        val looks = listOf(installed.manifest.phone, PhoneProfile("Kit", AssetId("wall-of-kit")))
        val devices = looks.mapIndexed { at, look -> Device(PhoneId("p$at"), ContactId("kit"), profile = look) }
        val table = PhonesTable.TABLE.encode(PhonesTable(devices))
        val title = installed.copy(tables = mapOf(PhonesTable.TABLE.name to table))
        val tasks = (RuntimeEnvironment.getApplication() as FrameApp).tasks
        val graph = TestGraph(tasks, TestPacks()).graph
        val cues = TitleCues()
        val hand = mutableStateOf(looks.first())
        var asked = NONE
        var set: PhoneSet? = null
        Robolectric.buildActivity(ComponentActivity::class.java).setup().use { owner ->
            val view = ComposeView(owner.get())
            owner.get().setContentView(view)
            view.setContent {
                StudioTheme {
                    val sets =
                        rememberPhoneSets(graph, title, cues) {
                            asked++
                            null
                        }
                    set = sets(hand.value)
                }
            }

            fun settle() = repeat(ROUNDS) { frames.step() }
            settle()
            assertTrue(asked > NONE)
            val first = cues.notices
            assertNotNull(first)
            val ash = assertNotNull(set)
            asked = NONE
            hand.value = looks.last()
            settle()
            assertNotSame(first, cues.notices)
            assertNotSame(ash, set)
            assertEquals(NONE, asked)
        }
    }

    private companion object {
        const val NONE = 0
        const val ROUNDS = 8
    }
}
