package studio.ui.phone.examine

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import studio.engine.phone.Examination
import studio.script.model.ir.Target

/**
 * What lies open on a phone under examination. When the minutes are spent the open thing may be read to its end, because
 * nobody should lose the line he is reading. Nothing else opens, and the phone goes once he has turned away.
 */
@Stable
internal class ExamGate(
    visit: Examination,
    /** Whether he is away or a recap lies over the phone. What is under it is not drawn, and still open. */
    private val covered: () -> Boolean,
    private val look: (Target) -> Unit,
) {
    /** The name of this visit among all of the evening. */
    val visit: String = "${visit.exam.phone.value}@${visit.since}"
    private var open by mutableStateOf<Target?>(null)

    /** When the app comes back after the time is over, the page he was reading opens once more. It was paid for. */
    private var back = if (visit.over) visit.looks.map { it.target } else emptyList()
    var over by mutableStateOf(visit.over)
    var refused by mutableStateOf(false)
        private set
    val reading: Boolean get() = open != null

    fun allows(thing: Target): Boolean = !over || thing == open || thing in back

    /** False: it stays shut. */
    fun show(thing: Target): Boolean {
        if (!allows(thing)) return false.also { refuse() }
        back = emptyList()
        open = thing
        look(thing)
        return true
    }

    fun refuse() {
        refused = true
    }

    fun leave(thing: Target) {
        if (open != thing) return
        open = null
        if (covered()) back = listOf(thing)
    }
}

internal val LocalExamGate = staticCompositionLocalOf<ExamGate?> { null }

/**
 * For every page that shows one thing. On an examined phone the first time takes its minutes, and false means that the
 * time is over and nothing new opens. A page that was refused stays shut, also when the phone has gone back meanwhile.
 * On the player's own phone it is always true.
 */
@Composable
public fun mayShow(thing: Target): Boolean {
    val gate = LocalExamGate.current
    var shut by remember(thing) { mutableStateOf(gate?.allows(thing) == false) }
    if (gate != null && !shut) {
        DisposableEffect(gate, thing) {
            shut = !gate.show(thing)
            onDispose { gate.leave(thing) }
        }
    } else if (gate != null) {
        SideEffect { gate.refuse() }
    }
    return !shut
}
