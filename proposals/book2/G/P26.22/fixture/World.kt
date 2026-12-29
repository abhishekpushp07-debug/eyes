package studio.engine.world

data class Attempt(val tried: Set<Int> = emptySet())
data class Pending(val interaction: Int?, val attempts: Map<Int, Attempt> = emptyMap()) {
    fun attempt(index: Int) = attempts[index] ?: Attempt()
}
data class World(val pending: Pending) {
    val lastGood: World? get() = null
}
