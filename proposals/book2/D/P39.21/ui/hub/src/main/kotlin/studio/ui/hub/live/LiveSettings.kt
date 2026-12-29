package studio.ui.hub.live

import java.time.LocalTime
import studio.services.core.access.Pace

/** The writer retires the visit on restore, selection, permission or preference changes. */
class LiveSettings(
    private val current: () -> Visit?,
    private val lexicon: Lexicon,
    private val commit: (Visit, Values, requestPermission: Boolean) -> Boolean,
) {
    enum class Display {
        Story, Title, Nothing;

        /** Resolve at delivery so an earlier private schedule cannot override a later edit. */
        fun <T> main(story: T, publicVersion: T): T? = when (this) {
            Story -> story
            Title -> publicVersion
            Nothing -> null
        }
    }

    data class Values(val pace: Pace, val opening: LocalTime, val display: Display, val askAboutHours: Boolean)
    data class Selection(val title: String, val occurrence: Long, val revision: Long)
    data class Receipt(val selection: Selection, val values: Values)
    enum class Destination { AppNotifications, ArrivalChannel }
    data class Disabled(val line: String, val button: String, val target: Destination)

    class Visit(
        val title: String,
        val cadence: ChoiceCadence,
        val permitsStoryHours: Boolean,
        val permission: NotificationPermission,
        val values: Values,
        val disabled: Disabled? = null,
    ) {
        val delivery: Display
            get() = if (disabled == null && permission == NotificationPermission.Granted && values.pace == Pace.Live) {
                values.display
            } else Display.Nothing

        companion object {
            /** Both the selected revision and the actual preference receipt must be independent of the saves. */
            fun recover(
                selected: Selection?,
                retained: Receipt?,
                cadence: ChoiceCadence,
                permitsStoryHours: Boolean,
                permission: NotificationPermission,
                disabled: Disabled?,
            ): Visit? {
                if (selected == null || retained == null || selected != retained.selection ||
                    selected.title.isBlank() || selected.occurrence <= 0 || selected.revision !in 0 until Long.MAX_VALUE ||
                    !cadence.offered || !cadence.permits(retained.values.opening)) return null
                return Visit(selected.title, cadence, permitsStoryHours, permission, retained.values, disabled)
            }
        }
    }

    interface Lexicon {
        fun pace(value: Pace): String
        fun opening(hour: LocalTime): String
        fun display(value: Display): String
        fun askAboutHours(enabled: Boolean): String
    }

    class Section internal constructor(
        val title: String,
        val values: Values,
        val paceHint: String,
        val openingHint: String,
        val displayHint: String,
        val storyHint: String?,
        val disabled: Disabled?,
    )

    private var owner: Visit? = null
    private var visible: Section? = null

    fun observe(): Section? {
        val visit = current()
        if (visit === owner) return visible
        visible = null
        owner = visit
        if (visit == null || visit.title.isBlank() || !visit.cadence.offered) return null
        val values = visit.values
        if (!visit.cadence.permits(values.opening)) return null
        val section = Section(
            visit.title, values, lexicon.pace(values.pace), lexicon.opening(values.opening),
            lexicon.display(values.display),
            if (visit.permitsStoryHours) lexicon.askAboutHours(values.askAboutHours) else null,
            visit.disabled,
        )
        if (owner !== visit || current() !== visit) return null
        visible = section
        return section
    }

    fun pace(section: Section, pace: Pace) = change(section, section.values.copy(pace = pace))

    fun opening(section: Section, hour: LocalTime) = change(section, section.values.copy(opening = hour))

    fun display(section: Section, display: Display) = change(section, section.values.copy(display = display))

    fun askAboutHours(section: Section, enabled: Boolean) =
        section.storyHint != null && change(section, section.values.copy(askAboutHours = enabled))

    fun openSystemSettings(section: Section, open: (Destination) -> Unit): Boolean {
        val visit = owner ?: return false
        val target = visit.disabled?.target ?: return false
        if (section !== visible || current() !== visit) return false
        visible = null // Require a fresh system observation even on a lost navigation reply.
        open(target)
        return true
    }

    private fun change(section: Section, next: Values): Boolean {
        val visit = owner ?: return false
        if (section !== visible || next == visit.values || !visit.cadence.permits(next.opening)) return false
        if (current() !== visit) return false
        val ask = visit.values.display == Display.Nothing && next.display != Display.Nothing &&
            visit.permission == NotificationPermission.MayAsk
        visible = null // Even an uncertain handoff needs reconciliation before another edit.
        return commit(visit, next, ask)
    }
}
