package studio.ui.hub.live

import java.time.LocalTime
import studio.services.core.access.EpisodeAccess
import studio.services.core.access.Pace

/** Display fields from the proposed P39.03 binding. Missing table means no offer. */
data class ChoiceCadence(
    val offered: Boolean,
    val suggested: Pace,
    val opening: LocalTime,
    val quietStart: LocalTime,
    val quietEnd: LocalTime,
) {
    fun permits(hour: LocalTime): Boolean {
        if (listOf(quietStart, quietEnd, hour).any { it.second != 0 || it.nano != 0 }) return false
        val quiet = (quietEnd.toSecondOfDay() - quietStart.toSecondOfDay()).mod(86400)
        return quiet >= 8 * 3600 && (hour.toSecondOfDay() - quietStart.toSecondOfDay()).mod(86400) >= quiet
    }
}

enum class Surface { Playing, Ending, TitlePage }
enum class NotificationPermission { Granted, MayAsk, Disabled }

/** Replace this identity on navigation, restore or any change to the observed inputs. */
class Visit(
    val title: String,
    val surface: Surface,
    val completedEpisode: Int,
    val access: EpisodeAccess?,
    val cadence: ChoiceCadence?,
    val permission: NotificationPermission,
)

class Cards internal constructor(val order: List<Pace>, val opening: LocalTime)
class Explanation internal constructor()
data class Preference(val pace: Pace, val opening: LocalTime?)

/** One retained instance under a serial writer. A null entry records a shown, unanswered sheet. */
class LiveChoice(private val current: () -> Visit?, alreadyAsked: Boolean) {
    private val choices = mutableMapOf<String, Preference?>()
    private var active: Visit? = null
    private var cards: Cards? = null
    private var explanation: Explanation? = null
    private var asked = alreadyAsked

    fun preference(title: String): Preference? = choices[title]

    fun show(): Cards? {
        val visit = current() ?: return null
        if (visit.surface != Surface.TitlePage || visit.completedEpisode != 1) return null
        if (visit.title.isBlank() || visit.title in choices) return null
        when (visit.access) {
            EpisodeAccess.Ready -> Unit
            is EpisodeAccess.Unavailable, is EpisodeAccess.Waiting, null -> return null
        }
        val cadence = visit.cadence ?: return null
        if (!cadence.offered || !cadence.permits(cadence.opening)) return null
        val order = when (cadence.suggested) {
            Pace.Own -> listOf(Pace.Own, Pace.Live)
            Pace.Live -> listOf(Pace.Live, Pace.Own)
        }
        active = visit
        choices[visit.title] = null
        explanation = null
        return Cards(order, cadence.opening).also { cards = it }
    }

    fun choose(sheet: Cards, pace: Pace, opening: LocalTime = sheet.opening): Explanation? {
        val visit = current() ?: return null
        if (visit !== active || sheet !== cards) return null
        if (pace == Pace.Live && visit.cadence?.permits(opening) != true) return null
        cards = null
        choices[visit.title] = Preference(pace, opening.takeIf { pace == Pace.Live })
        if (pace == Pace.Own || asked || visit.permission != NotificationPermission.MayAsk) return null
        return Explanation().also { explanation = it }
    }

    /** Only a separate action on the explanation may ask the OS. Consume before dispatch. */
    fun request(screen: Explanation): Boolean {
        val visit = current() ?: return false
        if (visit !== active || screen !== explanation || asked) return false
        explanation = null
        asked = true
        return true
    }

    fun dismiss(visit: Visit) {
        if (visit !== active) return
        active = null
        cards = null
        explanation = null
    }

    /** Advisory only. Refusal changes the observed OS status and never the chosen hour. */
    fun notificationsEnabled(): Boolean {
        val visit = current() ?: return false
        return visit.permission == NotificationPermission.Granted && choices[visit.title]?.pace == Pace.Live
    }
}
