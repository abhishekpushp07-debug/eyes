package studio.surfaces

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import kotlinx.collections.immutable.toPersistentList
import kotlinx.collections.immutable.toPersistentMap
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.kernel.PinId
import studio.script.model.ir.ClaimId
import studio.script.model.ir.Target
import studio.surfaces.cross.BoardEditor
import studio.surfaces.cross.CrossState
import studio.surfaces.cross.argumentBoard
import studio.surfaces.cross.identified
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
                    gate to ArgumentSample.CLOSED,
                    ClaimId("recorder") to ArgumentSample.HATCH,
                    ClaimId("machine") to ArgumentSample.MACHINE,
                )
            }

            BoardMode.SINGLE -> {
                mapOf(gate to ArgumentSample.CLOSED)
            }

            BoardMode.ORDER -> {
                emptyMap()
            }
        }
    val receipt = Target.Pin(PinId("P01"))
    val clock = Target.Pin(PinId("P02"))
    val evidence = listOf(receipt to ArgumentSample.WARM, clock to ArgumentSample.CLOCK).identified()
    val state =
        remember(mode) {
            val length = if (mode == BoardMode.ORDER) ORDERED else SINGLE
            CrossState<ClaimId, Target>(claims.keys.toList(), setOf(length)).apply {
                if (mode == BoardMode.CLAIMS) choose(gate)
                order.set(FIRST, receipt)
                if (mode == BoardMode.ORDER) order.set(SECOND, clock)
            }
        }
    val editor = remember(state) { BoardEditor(state) }
    argumentBoard(ArgumentSample.CALLS, claims.toPersistentMap(), editor, evidence.toPersistentList()) {}
}

private const val FIRST = 0
private const val SECOND = 1
private const val SINGLE = 1
private const val ORDERED = 3
