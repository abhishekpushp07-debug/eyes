package studio.engine.query

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import java.lang.reflect.Method
import java.lang.reflect.Modifier

/** Everything that public names lead to from [root], each with the way to it. */
internal fun leaves(root: Any?): Map<String, String> = buildMap { collect("", root) }

/** What differs between two of them. */
internal fun Map<String, String>.unlike(other: Map<String, String>): Map<String, Pair<String?, String?>> =
    (keys + other.keys).filter { this[it] != other[it] }.associateWith { this[it] to other[it] }

private fun MutableMap<String, String>.collect(
    path: String,
    value: Any?,
) {
    when {
        value is Function<*> -> Unit
        value is Flow<*> -> collect(path, runBlocking { value.first() })
        value is Map<*, *> -> value.forEach { (key, held) -> collect("$path[$key]", held) }
        value is Iterable<*> -> value.forEachIndexed { index, held -> collect("$path[$index]", held) }
        value == null || value.isWhole() -> put(path, value.toString())
        else -> open(path, value)
    }
}

private fun MutableMap<String, String>.open(
    path: String,
    value: Any,
) {
    put(path, value.javaClass.simpleName)
    for (name in value.javaClass.methods
        .filter { it.isPublicName() }
        .sortedBy { it.name }) {
        name.trySetAccessible()
        collect("$path.${name.name}", name.invoke(value))
    }
}

private fun Any.isWhole(): Boolean = this is Enum<*> || !(this is Pair<*, *> || javaClass.name.startsWith("studio."))

/** The compiler puts a dollar sign into the name of what is internal. */
private fun Method.isPublicName(): Boolean =
    (name.startsWith("get") || name.startsWith("is")) && parameterTypes.isEmpty() && '$' !in name &&
        !isSynthetic && !Modifier.isStatic(modifiers) && declaringClass != Any::class.java
