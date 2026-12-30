package studio.app.walk.hands

import studio.app.walk.Asked
import studio.app.walk.Can
import studio.app.walk.Glass
import studio.app.walk.Hand
import studio.app.walk.Lost
import studio.app.walk.Seen
import studio.app.walk.Ways
import studio.app.walk.await
import studio.app.walk.button
import studio.app.walk.find
import studio.engine.vm.Input
import studio.kernel.ThreadId
import studio.script.model.LexKeys

/** The story offers something to keep. He goes to where it stands and keeps it. */
internal object ClaimHand : Hand {
    override val answers = setOf(Ways.CLAIM)

    override fun play(
        glass: Glass,
        asked: Asked,
    ) {
        val pin = (asked.input as Input.PinIt).pin
        val source =
            asked.frame.view.offers[pin]
                ?.source ?: throw Lost("The offer does not say where the thing stands")
        val place = source.substringAfter('(').substringBeforeLast(')')
        when (val kind = source.substringBefore('(')) {
            "message" -> glass.keepMessage(asked, ThreadId(place.substringBefore(',')), place.quoted())
            else -> throw Lost("No hand yet for a thing out of \"$kind\"")
        }
    }

    /** It lies in the chat, or before the first line of it, under a sign of its own. */
    private fun Glass.keepMessage(
        asked: Asked,
        chat: ThreadId,
        said: String,
    ) {
        asked.goTo(chat)
        val earlier = asked.words.text(LexKeys.CHAT_EARLIER_MESSAGE)

        fun line(): Seen? = shown.firstOrNull { Can.HOLD in it.can && it.tells(said) }
        val seen = await("the chat") { line() ?: button(earlier) ?: shown.firstOrNull { Can.SCROLL in it.can } }
        if (seen.says(earlier)) {
            press(seen)
            press(await("the button that keeps it") { button(asked.words.text(LexKeys.EVIDENCE_SAVE)) })
            return
        }
        hold(find("the message to keep") { Can.HOLD in it.can && it.tells(said) })
        val keep = asked.words.text(LexKeys.LIVE_MENU_SAVE, "evidence" to asked.words.text(LexKeys.EVIDENCE_TITLE))
        press(await("the line of the menu that keeps it") { button(keep) })
    }

    private fun String.quoted() = substringAfter('"').substringBeforeLast('"')
}
