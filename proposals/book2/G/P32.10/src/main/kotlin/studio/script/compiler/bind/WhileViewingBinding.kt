package studio.script.compiler.bind

import studio.script.model.ir.ViewCue
import studio.script.model.ir.ViewKey
import studio.script.model.ir.ViewKind

/** Input is decoded stage text plus compiler facts at each delivery node. */
internal object WhileViewingBinding {
    data class Stage(
        val pc: Int,
        val whileViewing: String,
        val settle: Int = 2,
        val fallback: Int = 20,
    )

    data class Site(
        val first: Boolean,
        val outcome: Boolean,
        val deadline: Boolean,
        val realTime: Boolean,
    )

    sealed interface Result
    data class Invalid(val pc: Int, val code: String) : Result
    class Bound(val cues: Map<Int, ViewCue>) : Result {
        fun coverage(): List<String> = cues.map { (pc, cue) ->
            "pc=$pc whileViewing=${cue.target.kind.name.lowercase()}(${cue.target.id}) fallback=${cue.fallback}s"
        }
    }

    private val selector = Regex("""(pin|file|thread)\(([^\s(),]+)\)""")

    fun bind(
        order: DeliveryOrder,
        sites: Map<Int, Site>,
        grants: Map<ViewKey, Set<Int>>,
        stages: List<Stage>,
    ): Result {
        val cues = buildMap<Int, ViewCue> {
            for (stage in stages) {
                val pc = stage.pc
                fun reject(reason: String) = Invalid(pc, "BIND_VIEWING_$reason")
                val site = sites[pc] ?: return reject("SITE")
                if (containsKey(pc)) return reject("DUPLICATE")
                if (site.first) return reject("FIRST")
                if (site.outcome) return reject("OUTCOME")
                if (site.deadline || site.realTime) return reject("TIMED")
                if (stage.settle !in 1..5) return reject("SETTLE_RANGE")
                if (stage.fallback !in 8..45) return reject("FALLBACK_RANGE")
                val match = selector.matchEntire(stage.whileViewing) ?: return reject("TARGET")
                val (kind, id) = match.destructured
                if (id.any { it.isWhitespace() || it.isISOControl() }) return reject("TARGET")
                val key = ViewKey(ViewKind.valueOf(kind.uppercase()), id)
                val nodes = grants[key] ?: return reject("UNKNOWN")
                if (!order.grantedBefore(nodes, pc)) return reject("UNREACHABLE")
                put(pc, ViewCue(key, stage.settle, stage.fallback))
            }
        }
        return Bound(cues)
    }
}
