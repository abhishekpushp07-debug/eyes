package studio.engine.world

data class Attempt(val tried: Set<Int>)
data class Pending(val attempts: Map<Int, Attempt>) {
    fun attempt(index: Int) = attempts[index] ?: Attempt(emptySet())
}
data class World(val pending: Pending, val score: Int = 0)
