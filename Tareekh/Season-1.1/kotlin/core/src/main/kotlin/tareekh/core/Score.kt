package tareekh.core

import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min

/** Points, streak, risk, tea and cards. The same rules as engine/score.js, tested on the same runs. */
data class Run(
    var cup: Int, var pot: Int = 0, var score: Int = 0, var streak: Int = 1, var tea: Int = cup, val cards: MutableList<String> = mutableListOf(),
    var comeback: Boolean = false, var count: Int = 0, var clean: Int = 0, var biggest: Int = 0, val forgiven: MutableSet<Int> = mutableSetOf(), val trace: MutableList<Pair<String, Int>> = mutableListOf()
)

enum class Why { STREAK, RISK, AFTER, PERFECT, THREE, PAIR, COMEBACK, GAWAH, TEA }

data class Earned(val points: Int, val why: List<Pair<Why, Double>>)

sealed interface Slip {
    data object Forgiven : Slip
    data class Safe(val lost: Int, val dropped: Boolean) : Slip
    data class Fall(val lost: Int, val pot: Int, val streak: Int) : Slip
    data object None : Slip
}

object Score {
    private val kind = mapOf("search" to "nazar", "spot" to "nazar", "line" to "nazar", "scrub" to "nazar", "redact" to "nazar", "confront" to "sawaal", "pick" to "sawaal", "link" to "sawaal",
        "match" to "sawaal", "sort" to "sawaal", "lock" to "sawaal", "listen" to "sawaal", "beat" to "waqt", "hold" to "waqt")
    private val tags = mapOf("kadak" to listOf("chai"), "zidd" to listOf("garam"), "nazar" to listOf("nazar"), "sakht" to listOf("sawaal"), "theek" to listOf("waqt"), "himmat" to listOf("khatra"),
        "adrak" to listOf("chai", "garam"), "gawah" to listOf("sawaal", "garam"), "khoji" to listOf("nazar", "chai"), "ghadi" to listOf("waqt", "garam"), "beema" to listOf("khatra", "chai"), "tijori" to listOf("garam", "khatra"))
    private fun half(x: Double) = floor(x + .5).toInt()
    private fun tens(x: Double) = half(x / 10) * 10

    fun base(chapter: Int) = 90 + 10 * chapter
    fun stars(points: Int, par: Int): Int { val x = points.toDouble() / par; return if (x >= 2.8) 3 else if (x >= 1.5) 2 else if (x >= .6) 1 else 0 }
    fun held(r: Run, tag: String) = r.cards.count { tag in tags.getValue(it) }
    fun take(r: Run, card: String) { require(card in tags); r.cards += card; if (card == "kadak") r.tea += 2 }

    fun earn(r: Run, chapter: Int, scene: String, play: String, risk: Boolean, missed: Boolean, perfect: Boolean): Earned {
        val own = kind[play] ?: "waqt"
        val held = max(held(r, if (risk) "khatra" else own), held(r, own))
        val together = if (held >= 3) 3.0 else if (held == 2) 1.5 else 1.0
        var p = (base(chapter) * r.streak).toDouble()
        val why = mutableListOf(Why.STREAK to r.streak.toDouble())
        if (risk) { val k = if ("himmat" in r.cards) 4.0 else 3.0; p *= k; why += Why.RISK to k }
        if (missed) { p = base(chapter) * .5; why.clear(); why += Why.AFTER to 1.0 }
        if (perfect && !missed) { p *= 3; why += Why.PERFECT to 3.0 }
        if (together > 1 && !missed) { p *= together; why += (if (together == 3.0) Why.THREE else Why.PAIR) to together }
        if (r.comeback && !missed) { p *= 2; r.comeback = false; why += Why.COMEBACK to 2.0 }
        val points = tens(p)
        r.pot += points
        r.count++
        if (play == "confront" && "gawah" in r.cards && !missed) { r.pot *= 2; why += Why.GAWAH to 2.0 }
        if (missed) r.clean = 0 else {
            r.streak = min(5, r.streak + 1 + if (perfect && "ghadi" in r.cards) 2 else 0)
            r.clean++
            if (r.clean % 3 == 0 && r.tea < r.cup) { r.tea++; why += Why.TEA to 1.0 }
        }
        r.trace += scene to r.score + r.pot
        r.biggest = max(r.biggest, points)
        return Earned(points, why)
    }

    fun miss(r: Run, part: Int, risk: Boolean, fell: Boolean, dropped: Boolean): Slip {
        if ("zidd" in r.cards && r.forgiven.add(part)) return Slip.Forgiven
        if (!risk) {
            if (r.streak > 1) r.streak--
            if (r.pot == 0 || dropped) return Slip.Safe(0, dropped)
            val lost = tens(r.pot * .25)
            r.pot -= lost
            return Slip.Safe(lost, true)
        }
        if (fell) return Slip.None
        val pot = r.pot
        val streak = r.streak
        r.pot = if ("beema" in r.cards) half(pot / 2.0) else 0
        r.streak = 1
        r.comeback = true
        return Slip.Fall(pot - r.pot, pot, streak)
    }

    /** One cup of tea brings a lost risk back. */
    fun back(r: Run, pot: Int, streak: Int) { r.tea--; r.pot = pot; r.streak = if ("adrak" in r.cards) min(5, streak + 1) else streak; r.comeback = false }
    fun bank(r: Run): Int { val got = r.pot; if (got == 0) return 0; r.score += got; r.pot = 0; if ("tijori" !in r.cards) r.streak = 1; return got }
}
