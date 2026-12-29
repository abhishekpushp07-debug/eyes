package studio.engine.vm

// JVM-only support for the selected declarations. No persistence or serialization.
typealias PersistentList<T> = List<T>
fun <T> persistentListOf() = emptyList<T>()
fun <T> List<T>.adding(item: T) = this + item
data class Emit(val marker: Int)

class Result(private val step: Step?) {
    fun getOrNull(): Step? = step
}
