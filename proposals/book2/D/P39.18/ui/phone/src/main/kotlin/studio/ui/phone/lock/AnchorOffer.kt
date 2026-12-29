package studio.ui.phone.lock

/** A serial writer supplies an identity only while its exact unanswered anchor is still selected. */
class AnchorOffer(
    private val current: () -> Visit?,
    private val lexicon: Lexicon,
    private val elapsedMs: () -> Long,
    private val breathMs: Long,
    private val notificationsAllowed: () -> Boolean,
    private val send: (Visit, Intent) -> Outcome,
) {
    class Visit(val storyClock: String, val minute: Int, val firstTime: Boolean, val reduceMotion: Boolean)

    interface Lexicon {
        fun until(minute: Int): String
        fun tonight(minute: Int): String
        fun onlyTonight(minute: Int, notificationsAllowed: Boolean): String
        val now: String
    }

    enum class Transition { Sleep, Cut }
    enum class Action { Tonight, Now }
    data class Choices(val until: String, val explanation: String?, val tonight: String, val now: String)
    class Lock internal constructor(val storyClock: String, val transition: Transition, val choices: Choices?)

    sealed interface Intent {
        data class Wait(val requestNotification: Boolean) : Intent
        data object Now : Intent
        data object Close : Intent
    }

    sealed interface Outcome {
        data class TitlePage(val untilEpochMs: Long) : Outcome
        data object Continued : Outcome
        data object Closed : Outcome
        data object Held : Outcome
    }

    private var owner: Visit? = null
    private var visible: Lock? = null
    private var started = 0L

    /** Observe on entry and after the breath. The story clock stays independent of elapsed time. */
    fun observe(): Lock? {
        val visit = current()
        if (visit !== owner) {
            owner = visit
            visible = null
            if (visit == null || visit.minute !in 0 until 1440 || visit.storyClock.isBlank()) return null
            started = elapsedMs()
            val transition = if (visit.reduceMotion) Transition.Cut else Transition.Sleep
            visible = Lock(visit.storyClock, transition, null)
        }
        val lock = visible ?: return null
        if (visit == null || lock.choices != null || elapsedMs() - started < breathMs) return lock
        val minute = visit.minute
        val explanation = if (visit.firstTime) lexicon.onlyTonight(minute, notificationsAllowed()) else null
        val choices = Choices(lexicon.until(minute), explanation, lexicon.tonight(minute), lexicon.now)
        if (current() !== visit) return null
        return Lock(lock.storyClock, lock.transition, choices).also { visible = it }
    }

    fun choose(lock: Lock, action: Action): Outcome {
        if (lock.choices == null) return Outcome.Held
        return answer(lock, action)
    }

    fun close(lock: Lock): Outcome = answer(lock, null)

    private fun answer(lock: Lock, action: Action?): Outcome {
        val visit = owner ?: return Outcome.Held
        if (lock !== visible || current() !== visit) return Outcome.Held
        visible = null // Consume before dispatch, including a lost acknowledgement.
        val intent = when (action) {
            Action.Tonight -> Intent.Wait(notificationsAllowed())
            Action.Now -> Intent.Now
            null -> Intent.Close
        }
        if (current() !== visit) return Outcome.Held
        return send(visit, intent)
    }
}
