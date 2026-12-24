package studio.app

import studio.engine.session.TitleSession
import studio.kernel.TitleId

/** Only the selected ID survives process death. A live session always belongs to the current process. */
internal sealed interface RootState {
    data class Hub(
        val message: String? = null,
        val failedTitle: TitleId? = null,
    ) : RootState

    data class Booting(
        val titleId: TitleId,
    ) : RootState

    data class InTitle(
        val titleId: TitleId,
        val session: TitleSession,
    ) : RootState

    val savedId: String?
        get() =
            when (this) {
                is Hub -> null
                is Booting -> titleId.value
                is InTitle -> titleId.value
            }

    companion object {
        fun restore(savedId: String?): RootState = savedId?.let { TitleId.of(it).getOrNull() }?.let(::Booting) ?: Hub()
    }
}

internal sealed interface RootEvent {
    data class Open(
        val title: TitleId,
    ) : RootEvent

    data class Ready(
        val title: TitleId,
        val session: TitleSession,
    ) : RootEvent

    data class Failed(
        val title: TitleId,
        val message: String,
    ) : RootEvent

    data object Exit : RootEvent
}

/** Side effects (including flush on exit) are serialized by the owner before publishing the transition. */
internal fun RootState.next(event: RootEvent): RootState =
    when (this) {
        is RootState.Hub -> advance(event)
        is RootState.Booting -> advance(event)
        is RootState.InTitle -> advance(event)
    }

private fun RootState.Hub.advance(event: RootEvent): RootState =
    when (event) {
        is RootEvent.Open -> RootState.Booting(event.title)
        is RootEvent.Ready, is RootEvent.Failed, RootEvent.Exit -> this
    }

private fun RootState.Booting.advance(event: RootEvent): RootState =
    when (event) {
        is RootEvent.Open -> this
        is RootEvent.Ready -> if (event.title == titleId) RootState.InTitle(titleId, event.session) else this
        is RootEvent.Failed -> if (event.title == titleId) RootState.Hub(event.message, event.title) else this
        RootEvent.Exit -> RootState.Hub()
    }

private fun RootState.InTitle.advance(event: RootEvent): RootState =
    when (event) {
        is RootEvent.Open, is RootEvent.Ready, is RootEvent.Failed -> this
        RootEvent.Exit -> RootState.Hub()
    }
