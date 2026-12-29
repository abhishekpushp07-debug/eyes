package studio.engine.phone

import studio.engine.session.Intent
import studio.engine.session.MAX_ENTRIES
import studio.engine.session.SessionActor
import studio.engine.session.SessionStatus
import studio.engine.session.ViewState
import studio.engine.vm.Input
import studio.script.model.ir.Target

/** The examination on the actor's own thread, where it decides what a session takes and what it refuses. */
internal fun SessionActor.examination(): Examination? = output.current.run { examination(title, looks) }

/** On somebody else's phone nothing is taken that its owner could notice. */
internal fun SessionActor.refuses(intent: Intent): Boolean =
    examination() != null && intent.touches(output.current.interaction)

internal fun SessionActor.refuses(input: Input): Boolean = refuses(Intent.Play(input))

/**
 * A wrong code that the writer has an answer for costs what every other wrong code costs, also when it was chosen as a
 * reason. A reason may stand for several codes: whoever has typed one of them has paid for it.
 */
internal fun SessionActor.tried(input: Input): ViewState {
    val frame = output.current
    val codes = meant(input).filterIsInstance<Target.Text>()
    val known = frame.askedLock()?.let { lock -> frame.looks.mapNotNull { it.target.triedAt(lock) } }.orEmpty()
    val paid = codes.isEmpty() || codes.any { it.folded in known }
    return if (paid) frame.viewState else looked(Intent.Look(frame.playback, codes.first()))
}

private fun SessionActor.meant(input: Input): List<Target> =
    when (input) {
        is Input.Submit -> {
            listOf(input.target)
        }

        is Input.Choose -> {
            episode.interactions
                .getOrNull(
                    input.interaction,
                )?.options
                ?.getOrNull(input.option)
                ?.targets
                .orEmpty()
        }

        else -> {
            emptyList()
        }
    }

/** The view with one look more, or the same view when the save remembers nothing of it. */
internal fun SessionActor.looked(intent: Intent.Look): ViewState {
    val frame = output.current
    val view = frame.viewState
    if (intent.playback != frame.playback || frame.status != SessionStatus.PLAYING) return view
    val hand = Phones.inHand(frame)?.takeIf { frame.looks.size < MAX_ENTRIES } ?: return view
    val phone = PhoneContents(title, frame, hand.phone, files.visible(frame)?.visible)
    val thing = phone.looked(frame.looks, intent.target) ?: return view
    val look =
        Look(frame.episode.season.value, frame.episode.episode, hand.phone, thing, Phones.visit(frame.view, hand))
    return view.copy(player = view.player.copy(looks = frame.looks.adding(look)))
}
