package studio.surfaces.field

import androidx.compose.runtime.Composable
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.ui.testkit.ShotConfig

/** The whole page with its two switches, where it is tightest: with large letters. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
@Suppress("MagicNumber") // Minutes of the run, and calls.
internal class WordsShotsTest {
    private val late = HouseSample.run(HouseSample.late)
    private val hands = Hands({})

    @Test
    fun theWatchInWords() =
        shot("field-words-watch", FieldForm.WORDS) { watchWords(watch(), GATE, emptyList(), hands) }

    @Test
    fun theWalkInWords() =
        shot("field-words-walk", FieldForm.WORDS) {
            followScene(StreetSample.walk("lamps.far"), null, "Stay behind the umbrella. Nobody may turn round.")
        }

    @Test
    fun theRaidInWords() {
        val draft = RaidDraft(HouseSample.brief, mapOf("two" to "side")).also { it.pick(HouseSample.unit("four")) }
        shot("field-words-raid", FieldForm.WORDS) {
            raidScene(draft, null, "Somebody will run. Which door does each unit take?")
        }
    }

    @Test
    fun theRunInWords() =
        shot("field-words-run", FieldForm.WORDS) {
            runWords(HouseSample.sent(HouseSample.late, minute = 6, said = 3), late) {}
        }

    @Test
    fun theWatchWithoutAClock() =
        shot("field-slow-watch", FieldForm.SLOW) { watchScene(watch(), GATE, GateSample.stills, hands = hands) }

    @Test
    fun theRunWithoutAClock() =
        shot("field-slow-run", FieldForm.SLOW) {
            runStage(HouseSample.sent(HouseSample.late, minute = 3, said = 2), late, HouseSample.plan) {}
        }

    /** The gate was empty, and he has kept the van. */
    private fun watch() = GateSample.scene(kept = listOf(600), elapsedMs = 41_000)

    private fun shot(
        name: String,
        form: FieldForm,
        scene: @Composable () -> Unit,
    ) = fieldShots(name, listOf(ShotConfig.ACCESSIBLE_FONT)) { fieldPage(form, {}, scene) }

    private companion object {
        const val GATE = "Watch the gate. Bring back the picture that shows who has a key."
    }
}
