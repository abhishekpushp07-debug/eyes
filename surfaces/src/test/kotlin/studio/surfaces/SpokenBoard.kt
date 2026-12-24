package studio.surfaces

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import kotlinx.collections.immutable.persistentMapOf
import kotlinx.collections.immutable.toPersistentList
import studio.kernel.PinId
import studio.script.model.LexKeys
import studio.script.model.Lexicons
import studio.script.model.ir.ClaimId
import studio.script.model.ir.Target
import studio.surfaces.cross.BoardEditor
import studio.surfaces.cross.CrossState
import studio.surfaces.cross.argumentBoard
import studio.surfaces.cross.identified

internal fun spokenBoard() {
    val first = Target.Pin(PinId("P01"))
    val second = Target.Pin(PinId("P02"))
    val choices = listOf(first to WARM, second to SLIP).identified().toPersistentList()
    val board = BoardEditor(CrossState<ClaimId, Target>(emptyList(), setOf(COUNT)))
    val sent = mutableListOf<Target>()
    val confirm = Lexicons.defaults.text(LexKeys.DECISION_CONFIRM)
    val attach = Lexicons.defaults.text(LexKeys.EVIDENCE_ATTACH)
    spokenScreen({ argumentBoard("Order", persistentMapOf(), board, choices, sent::add) }) {
        for (name in listOf(SLIP, WARM)) {
            nodes().first { it.clickable && attach in it.label }.activate()
            pick(name)
        }
        custom(Lexicons.defaults.text(LexKeys.ORDER_EARLIER))
        val button = nodes().single { it.label == confirm }
        val spoken = checkNotNull(button.config.getOrNull(SemanticsProperties.StateDescription))
        check(WARM in spoken && SLIP in spoken && spoken.indexOf(WARM) < spoken.indexOf(SLIP))
        check(sent.isEmpty())
        button.activate()
        check(sent.single() == Target.Sequence(listOf(first, second)))
    }
}

private const val WARM = "Warm receipt"
private const val SLIP = "Paper slip"
private const val COUNT = 2
