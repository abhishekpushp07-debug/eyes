package studio.app.book3

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import studio.kernel.TitleId
import studio.ui.settings.panel.AfterState
import studio.ui.settings.panel.DoorState
import studio.ui.settings.panel.ReplyState

/** What stands before the library, one thing at a time. What he has typed stays here when he turns the phone. */
internal sealed interface PanelStep {
    val title: TitleId

    /** The title opens for nobody yet. */
    class Door(
        override val title: TitleId,
        /** The words for him who was in before: why he sees the door again. */
        val again: String?,
        val state: DoorState,
    ) : PanelStep

    /** The writer answers in a new build. */
    class Answers(
        override val title: TitleId,
        val state: ReplyState,
    ) : PanelStep

    /** Three short questions about the episode he has finished. */
    class Questions(
        override val title: TitleId,
        val state: AfterState,
    ) : PanelStep
}

internal class PanelSteps {
    private val turn = Mutex()
    private val shown = MutableStateFlow<PanelStep?>(null)
    val now: StateFlow<PanelStep?> = shown.asStateFlow()

    /** Comes back when he is through with it. What is still open is asked only when it is this step's turn. */
    suspend fun take(next: suspend () -> PanelStep?): Unit =
        turn.withLock {
            val step = next() ?: return
            shown.value = step
            shown.first { it !== step }
        }

    fun done(step: PanelStep) {
        shown.compareAndSet(step, null)
    }
}
