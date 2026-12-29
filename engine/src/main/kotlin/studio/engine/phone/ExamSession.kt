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

/** A wrong code that the writer has an answer for costs what every other wrong code costs, also when it was chosen as a reason. */
internal fun SessionActor.tried(input: Input): ViewState {
    val frame = output.current
    val code =
        when (input) {
            is Input.Submit -> {
                input.target
            }

            is Input.Choose -> {
                episode.interactions
                    .getOrNull(
                        input.interaction,
                    )?.options
                    ?.getOrNull(input.option)
                    ?.targets
                    ?.firstOrNull()
            }

            else -> {
                null
            }
        }
    return if (code is Target.Text) looked(Intent.Look(frame.playback, code)) else frame.viewState
}

/** The view with one look more, or the same view when the save remembers nothing of it. */
internal fun SessionActor.looked(intent: Intent.Look): ViewState {
    val frame = output.current
    val view = frame.viewState
    if (intent.playback != frame.playback || frame.status != SessionStatus.PLAYING) return view
    val hand = Phones.inHand(frame)?.takeIf { frame.looks.size < MAX_ENTRIES } ?: return view
    val phone = PhoneContents(title, frame, hand.phone, files.visible(frame)?.visible)
    val thing = phone.looked(frame.looks, intent.target) ?: return view
    val look = Look(frame.episode.season.value, frame.episode.episode, hand.phone, thing, hand.since)
    return view.copy(player = view.player.copy(looks = frame.looks.adding(look)))
}
