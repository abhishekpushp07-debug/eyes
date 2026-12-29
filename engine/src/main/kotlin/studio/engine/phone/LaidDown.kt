package studio.engine.phone

import studio.engine.director.RevealedWorld
import studio.engine.session.ViewState
import studio.engine.session.ViewState.PhoneView
import studio.script.model.ir.OpContext

/** The phone is laid down as it stands, and the next one taken up as it was left. A new one shows its home screen. */
internal fun ViewState.takingUp(
    before: RevealedWorld,
    after: RevealedWorld,
): ViewState {
    val old = Phones.handAt(before, before.revealed) ?: return this
    val new = Phones.handAt(after, after.revealed) ?: return this
    if (old.since == new.since || old.phone == new.phone) return this
    val laid = PhoneView(route, openThread, lookOn(old, after), player.callsThrough, player.reelAt)
    val phones = player.phones.putting(old.phone, laid)
    val left = phones[new.phone]
    val page = left?.takeIf { it.thread == null || after.reaches(OpContext.InThread(it.thread)) }
    // What he has seen of its calls and its reels he has seen, also when the page he stood on is gone.
    val seen = player.copy(phones = phones, callsThrough = left?.callsThrough, reelAt = left?.reelAt)
    return copy(route = page?.route ?: HOME, openThread = page?.thread).copy(player = seen)
}

/** Only what was opened since the phone was taken up. An earlier look was closed again when it was laid down. */
private fun ViewState.lookOn(
    hand: Phones.Hand,
    view: RevealedWorld,
) = player.looks
    .lastOrNull {
        it.phone == hand.phone && it.since == hand.since &&
            it.season == view.raw.episode.season.value && it.episode == view.raw.episode.episode
    }?.target

/** An update may have taken the conversation away, or have given it to somebody else. */
private fun RevealedWorld.reaches(place: OpContext.InThread): Boolean =
    raw.cast.threads.any { it.id == place.id } && holds(place)

private const val HOME = "home"
