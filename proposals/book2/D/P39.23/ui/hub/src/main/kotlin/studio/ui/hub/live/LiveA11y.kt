package studio.ui.hub.live

import java.time.LocalTime
import studio.services.core.access.EpisodeAccess
import studio.services.core.access.Pace

/** Bind localized labels to the same visit-bound actions as the visible controls. */
object LiveA11y {
    class RadioButton(val label: String, val select: () -> Unit) {
        val weight = 1
        val selected = false // Choosing either card ends the sheet.
    }
    class RadioGroup(val buttons: List<RadioButton>)
    class Button(val label: String, val click: () -> Boolean)
    class ExplanationPanel(val description: String, val allow: Button)
    class WaitingPanel(val dayAndHour: String, val phone: Button, val openNow: Button)
    class Edit<T>(val description: String, val set: (T) -> Boolean)
    class SettingsPanel(
        val pace: Edit<Pace>,
        val opening: Edit<LocalTime>,
        val display: Edit<LiveSettings.Display>,
        val storyHours: Edit<Boolean>?,
        val system: Button?,
    )

    fun cards(
        choice: LiveChoice,
        sheet: Cards,
        opening: LocalTime,
        label: (Pace, LocalTime) -> String,
        explain: (Explanation) -> Unit,
    ) = RadioGroup(sheet.order.map { pace ->
        RadioButton(label(pace, opening)) { choice.choose(sheet, pace, opening)?.let(explain) }
    })

    fun explanation(
        choice: LiveChoice,
        screen: Explanation,
        description: String,
        allow: String,
        request: () -> Unit,
    ) = ExplanationPanel(description, Button(allow) {
        if (!choice.request(screen)) false else {
            request()
            true
        }
    })

    fun waiting(
        row: WaitingRow,
        display: WaitingRow.Display,
        phone: String,
        openNow: String,
        openPhone: () -> Boolean,
    ): WaitingPanel? {
        if (display.access !is EpisodeAccess.Waiting || row.observe() !== display) return null
        val time = display.arrival?.takeIf { it.isNotBlank() } ?: return null
        return WaitingPanel(time, Button(phone) { row.observe() === display && openPhone() },
            Button(openNow) { row.openNow(display) })
    }

    fun settings(
        settings: LiveSettings,
        section: LiveSettings.Section,
        openSystem: (LiveSettings.Destination) -> Unit,
    ) = SettingsPanel(
        Edit(section.paceHint) { settings.pace(section, it) },
        Edit(section.openingHint) { settings.opening(section, it) },
        Edit(section.displayHint) { settings.display(section, it) },
        section.storyHint?.let { hint -> Edit(hint) { settings.askAboutHours(section, it) } },
        section.disabled?.let { disabled ->
            Button(disabled.button) { settings.openSystemSettings(section, openSystem) }
        },
    )
}
