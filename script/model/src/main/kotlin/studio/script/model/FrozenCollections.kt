package studio.script.model

import kotlinx.serialization.KSerializer
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.MapSerializer
import kotlinx.serialization.builtins.SetSerializer
import kotlinx.serialization.encoding.Decoder

// Freeze both entry points. Generated serializers bypass secondary constructors during decoding.
internal fun <T> Collection<T>.frozenList(): List<T> = buildList(size) { addAll(this@frozenList) }

internal open class SnapshotSerializer<T>(
    private val delegate: KSerializer<T>,
    private val freeze: (T) -> T,
) : KSerializer<T> by delegate {
    override fun deserialize(decoder: Decoder): T = freeze(delegate.deserialize(decoder))
}

internal class FrozenListSerializer<T>(
    item: KSerializer<T>,
) : SnapshotSerializer<List<T>>(ListSerializer(item), { it.frozenList() })

internal fun <T> Collection<T>.frozenSet(): Set<T> = buildSet(size) { addAll(this@frozenSet) }

internal class FrozenSetSerializer<T>(
    item: KSerializer<T>,
) : SnapshotSerializer<Set<T>>(SetSerializer(item), { it.frozenSet() })

internal fun <K, V> Map<K, V>.frozenMap(): Map<K, V> = buildMap(size) { putAll(this@frozenMap) }

internal class FrozenMapSerializer<K, V>(
    key: KSerializer<K>,
    value: KSerializer<V>,
) : SnapshotSerializer<Map<K, V>>(MapSerializer(key, value), { it.frozenMap() })
