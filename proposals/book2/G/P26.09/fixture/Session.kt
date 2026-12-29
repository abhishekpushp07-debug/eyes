package studio.engine.vm

import studio.engine.world.World

// Local collection substitutions for the host run only. No wire codec or durability claim.
class PersistentList<T>(private val items: List<T>) : List<T> by items {
    fun adding(item: T) = PersistentList(items + item)
}
fun <T> persistentListOf() = PersistentList(emptyList<T>())
fun <T> Collection<T>.toPersistentList() = PersistentList(toList())
class Step(val world: World, val emits: List<Emit> = emptyList()) {
    val lastGood: World? = null
}
internal object Vm {
    fun applyRecorded(pack: studio.engine.session.Pack, world: World, input: Input) =
        studio.kernel.Outcome.Ok(pack.transition(input))
}
