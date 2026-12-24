package studio.surfaces

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.kernel.PinId
import studio.script.model.ir.ClaimId
import studio.script.model.ir.Target
import studio.surfaces.cross.CrossState
import studio.surfaces.cross.argumentBoard
import studio.ui.testkit.ShotConfig

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class CrossShotsTest {
    @Test
    fun claimsSingleAndOrderedEvidence() {
        BoardMode.entries.forEach { mode ->
            toolShot("cross-${mode.name.lowercase()}", ShotConfig.PhoneTall) { boardSample(mode) }
        }
    }
}

internal enum class BoardMode { CLAIMS, SINGLE, ORDER }

@Composable
internal fun boardSample(mode: BoardMode) {
    val gate = ClaimId("gate")
    val claims =
        when (mode) {
            BoardMode.CLAIMS -> {
                mapOf(
                    gate to "The gate is shut.",
                    ClaimId("recorder") to "The hatch is rattling.",
                    ClaimId("machine") to "A machine is feeding pages into the slot.",
                )
            }

            BoardMode.SINGLE -> {
                mapOf(gate to "The gate is shut.")
            }

            BoardMode.ORDER -> {
                emptyMap()
            }
        }
    val receipt = Target.Pin(PinId("P01"))
    val clock = Target.Pin(PinId("P02"))
    val evidence = listOf(receipt to "Warm receipt", clock to "Gate clock")
    val state =
        remember(mode) {
            val length = if (mode == BoardMode.ORDER) ORDERED else SINGLE
            CrossState<ClaimId, Target>(claims.keys.toList(), setOf(length)).apply {
                if (mode == BoardMode.CLAIMS) choose(gate)
                order.set(FIRST, receipt)
                if (mode == BoardMode.ORDER) order.set(SECOND, clock)
            }
        }
    argumentBoard("Which sound came through both calls?", claims, state, evidence) {}
}

private const val FIRST = 0
private const val SECOND = 1
private const val SINGLE = 1
private const val ORDERED = 3
