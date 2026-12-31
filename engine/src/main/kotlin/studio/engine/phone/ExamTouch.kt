package studio.engine.phone

import studio.engine.query.InteractionView
import studio.engine.session.Intent
import studio.engine.vm.Input
import studio.script.model.ir.Presentation

/**
 * True for whatever the owner of a phone could notice when he gets it back: words sent, a thing tapped, a notice
 * wiped away, a message no longer new, a story seen. While the phone is examined all of it is refused; everything else only moves
 * the player's eyes or fills his own notebook. No branch for the rest: a new intent does not compile before somebody decides.
 */
internal fun Intent.touches(waiting: InteractionView?): Boolean =
    when (this) {
        is Intent.Play -> {
            input.touches(waiting)
        }

        is Intent.Read, is Intent.Watch, is Intent.DismissNotice -> {
            true
        }

        is Intent.Focus, is Intent.Route, is Intent.View, is Intent.Scroll, is Intent.CoachSeen, is Intent.EditPage,
        is Intent.Write, is Intent.Look, is Intent.KeepOrder, is Intent.NamePin, is Intent.Lay,
        is Intent.Covered, is Intent.Unlock, is Intent.SetPace, is Intent.StartEpisode, is Intent.DismissRecap,
        is Intent.Slot, is Intent.KeepLength, is Intent.ReadOn,
        Intent.Hurry, Intent.Pause, Intent.Resume, Intent.ClearGate, Intent.AcknowledgeNotice, Intent.RetryStep,
        Intent.Close,
        -> {
            false
        }
    }

private fun Input.touches(waiting: InteractionView?): Boolean =
    when (this) {
        Input.Send, is Input.Act -> {
            true
        }

        // The same input picks a card of the player's own and a reply in the owner's name.
        is Input.Choose -> {
            waiting?.index == interaction && waiting.present == Presentation.REPLY
        }

        is Input.Present, is Input.Submit, is Input.Fill, is Input.PinIt, is Input.SavePin, is Input.DropPin,
        is Input.Dismiss, is Input.Hint, is Input.Timeout,
        -> {
            false
        }
    }
