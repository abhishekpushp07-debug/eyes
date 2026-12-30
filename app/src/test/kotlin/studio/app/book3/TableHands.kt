package studio.app.book3

import kotlinx.coroutines.launch
import studio.app.ActivityFrames
import studio.app.RootHost
import studio.app.RootState
import studio.app.SlicePlayer
import studio.app.action
import studio.app.labels
import studio.engine.director.DirectorMode
import studio.engine.phone.Phones
import studio.engine.session.Intent
import studio.kernel.PhoneId
import kotlin.test.assertEquals

/** He sits before the two notes of "The Grey Parcel", and nothing is laid out. */
internal fun ActivityFrames.atTheNotes(game: (SlicePlayer) -> Unit) =
    SlicePlayer(this).use { player ->
        player.toTheNotes()
        game(player)
    }

internal fun SlicePlayer.holds(phone: PhoneId) = Phones.inHand(state)?.phone == phone

internal fun SlicePlayer.leave() {
    host.exit()
    advanceUntil("the library") { host.state.value is RootState.Hub }
    settle(FEW_FRAMES)
}

internal fun SlicePlayer.inTheLibrary(does: suspend RootHost.() -> Boolean) {
    var done: Boolean? = null
    val here = host
    here.scope.launch { done = here.does() }
    advanceUntil("done in the library") { done != null }
    assertEquals(true, done)
}

internal fun SlicePlayer.toTheNotes() {
    openParcel()
    reachDecision()
    openTable(FIRST_NOTE)
}

internal fun SlicePlayer.lay(vararg traits: String = arrayOf("Tail of the g", "Dot of the i")): List<String> {
    for (trait in traits) repeat(BOTH_NOTES) { liftOut(trait) }
    return strip().also { assertEquals(traits.size, it.size, "$it") }
}

internal fun SlicePlayer.back() {
    activity.onBackPressedDispatcher.onBackPressed()
    settle(FEW_FRAMES)
}

/** He unlocks what lies in his hand and looks where the story shows something. */
internal fun SlicePlayer.goOn(
    wanted: String,
    ready: () -> Boolean,
) {
    settle()
    repeat(MANY_LOOKS) {
        if (ready()) return
        val now = state.director
        // The phone that has just come up refuses the first touches.
        if (now.locked &&
            nodes().firstOrNull { "Unlock" in it.labels() && it.action() != null }?.action()?.invoke() == true
        ) {
            settle(FEW_FRAMES)
        }
        if (now.mode == DirectorMode.WAITING_FOCUS) {
            now.notices.lastOrNull()?.let { session.intent(Intent.Focus(it.context)) }
        }
        pass()
        settle(FEW_FRAMES)
    }
    error("$wanted: ${state.director.mode} ${state.interaction?.index} ${nodes().flatMap { it.labels() }}")
}

internal fun SlicePlayer.strip() = nodes().flatMap { it.labels() }.filter { "Take off" in it }

private const val BOTH_NOTES = 2
internal const val FEW_FRAMES = 30
private const val MANY_LOOKS = 60
internal const val FIRST_NOTE = "Note without a name"
