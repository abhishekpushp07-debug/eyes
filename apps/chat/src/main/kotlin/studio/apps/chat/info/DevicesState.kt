package studio.apps.chat.info

import androidx.compose.runtime.Immutable
import studio.engine.query.OptionView
import studio.engine.query.Watch
import studio.engine.session.SessionState
import studio.kernel.Lexicon
import studio.kernel.StoryDate
import studio.kernel.StoryInstant
import studio.script.model.words.P53Words

private const val BETWEEN = " · "

/** A word on a button, and what is read out there: many rows have the same word. */
@Immutable
internal data class Press(
    val word: String,
    val voice: String,
)

/** The way to shut a row: the answer of the story, and the words for the first tap and the one that makes sure. */
@Immutable
internal data class Shutting(
    val answer: Int,
    val first: Press,
    val again: Press,
)

/** One row of the page. There is a way to shut it only while the story asks and the page can take whatever he says. */
@Immutable
internal data class DeviceRow(
    val name: String,
    val detail: String,
    val open: Boolean = true,
    val shutting: Shutting? = null,
)

/** Where the player's account is open. [question] is the one on the screen while the story asks about these rows. */
@Immutable
internal data class DevicesPage(
    val rows: List<DeviceRow>,
    val question: Int? = null,
    /** The answers that shut no row, in the words of the story. */
    val leave: List<OptionView> = emptyList(),
)

/** This phone, then the devices, then the apps that may read, each in the order they were let in. */
internal fun SessionState.devicesPage(words: Lexicon): DevicesPage {
    val asked = interaction?.takeIf { Watch.answeredByDevices(this) }
    val devices = Watch.devices(this)
    val today = view.storyClock?.date
    val here = DeviceRow(words.text(P53Words.THIS_PHONE), words.text(P53Words.ACTIVE_NOW))
    val rows = listOf(here) + devices.sortedBy { it.app }.map { it.row(words, today, asked != null) }
    if (asked == null) return DevicesPage(rows)
    val shuts = devices.mapNotNull { it.answer }
    return DevicesPage(rows, asked.index, asked.options.filter { !it.tried && it.index !in shuts })
}

private fun Watch.Device.row(
    words: Lexicon,
    today: StoryDate?,
    asked: Boolean,
): DeviceRow {
    val shut = words.text(if (app) P53Words.NOT_ALLOWED else P53Words.LOGGED_OUT).takeIf { !open }
    val last = active?.let { words.text(P53Words.LAST_ACTIVE, "time" to it.since(today)) }
    val detail = listOfNotNull(place, shut, last).joinToString(BETWEEN)
    val first = press(words.text(if (app) P53Words.TAKE_BACK else P53Words.LOG_OUT))
    val shutting = answer?.takeIf { asked }?.let { Shutting(it, first, press(words.text(P53Words.TAP_AGAIN))) }
    return DeviceRow(name, detail, open, shutting)
}

private fun Watch.Device.press(word: String) = Press(word, "$word, $name")

/** The day is only said when it is another one. */
private fun StoryInstant.since(today: StoryDate?): String =
    if (date == today) clock.format() else "${date.format()}, ${clock.format()}"
