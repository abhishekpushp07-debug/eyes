package studio.engine.world

data class World(val pending: Pending, val score: Int = 0) {
    val lastGood: World? get() = null
}
class Pending(val interaction: Int?)
