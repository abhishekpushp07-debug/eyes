package studio.surfaces.guide

enum class Guidance { Full, Light, Off }

/** Idle time is in foreground director time since the prompt finished being read. */
data class CoachContext(
    val idleMs: Long,
    val guidance: Guidance = Guidance.Full,
    val stuck: Int = 0,
    val lineArriving: Boolean = false,
    val hold: Boolean = false,
    val deadline: Boolean = false,
    val realTime: Boolean = false,
    val call: Boolean = false,
    val touched: Boolean = false,
    val anotherMarkVisible: Boolean = false,
    val promptSpoken: Boolean = true
) {
    init { require(idleMs >= 0 && stuck in 0..3) }
}

/** One controller per open prompt. The host persists a demonstration on the first visible frame. */
class CoachPolicy(private val recordShown: () -> Unit) {
    private var visible = false
    private var finished = false

    fun visible(
        context: CoachContext,
        firstTime: Boolean,
        returning: Boolean = false,
        claim: () -> Boolean = { true }
    ): Boolean {
        if (finished) return false
        with(context) {
            if (touched) finished = true
            val safe = !finished && !lineArriving && !hold && !deadline && !realTime && !call &&
                !anotherMarkVisible && promptSpoken && guidance != Guidance.Off
            val eligible = safe && (!(returning || guidance == Guidance.Light) || stuck >= 2)
            if (visible && !eligible) finished = true
            if (finished || !eligible) return false
            if (!visible && firstTime && idleMs >= 6_000) {
                // A second prompt may have consumed this skill since the opening snapshot.
                if (!claim()) {
                    finished = true
                    return false
                }
                recordShown()
                visible = true
            }
            return visible
        }
    }
}
