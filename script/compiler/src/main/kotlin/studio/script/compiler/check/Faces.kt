package studio.script.compiler.check

import studio.kernel.ContactId
import studio.script.model.Cast
import studio.script.model.ContactKind
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext

/** Finds the people whom a narration names, by name, alias or first name. */
internal class Faces(
    cast: Cast,
) {
    private val names: Map<String, ContactId> =
        buildMap {
            val people = cast.contacts.filter { it.kind != ContactKind.ME }
            for (person in people) (person.aliases + person.name).forEach { put(it, person.id) }
            for ((first, all) in people.groupBy { it.name.substringBefore(' ') }) {
                all.singleOrNull()?.let { putIfAbsent(first, it.id) }
            }
        }.filterKeys(String::isNotBlank)

    private val pattern =
        names.keys
            .sortedByDescending { it.length }
            .joinToString("|", """(?<![\p{L}\p{M}\p{N}])(?:""", """)(?![\p{L}\p{M}\p{N}])""") { Regex.escape(it) }
            .toRegex()

    fun named(text: String): Set<ContactId> =
        if (names.isEmpty()) {
            emptySet()
        } else {
            pattern.findAll(text).mapNotNullTo(mutableSetOf()) { names[it.value] }
        }
}

/** Where each op of an episode happens and, for a scene, who stands near. */
internal class Halls(
    private val faces: Faces,
    private val pack: EpisodePack,
    private val blocks: List<Int?>,
) {
    /** One stretch of a scene, and the branch of it. */
    private data class Hall(
        val scene: Int,
        val block: Int?,
    )

    val contexts: List<OpContext> =
        buildList {
            for (op in pack.ops) add((op as? Op.Enter)?.context ?: lastOrNull() ?: OpContext.InScene)
        }

    /** The op at which the scene began that this op belongs to. */
    private val scenes =
        pack.ops.indices.runningReduce { began, pc ->
            if (pack.ops[pc] is Op.Scene || contexts[pc] != contexts[began]) pc else began
        }

    private val named: Map<Hall, Set<ContactId>> =
        pack.ops.indices
            .filter { contexts[it] == OpContext.InScene }
            .groupBy { Hall(scenes[it], blocks[it]) }
            .mapValues { (_, ops) -> ops.flatMapTo(mutableSetOf()) { faces.named(pack.ops[it].told) } }

    /** Everybody who is named in the scene, in this branch of it or with this option. Null when that is nobody. */
    fun near(
        pc: Int,
        option: Int?,
    ): Set<ContactId>? {
        val ask = (pack.ops[pc] as? Op.Ask)?.let { pack.interactions[it.interaction] }
        val answer = option?.let { ask?.options?.get(it) }?.outcome.orEmpty()
        val here = faces.named((answer + pack.ops[pc]).joinToString("\n") { it.told })
        val hall =
            if (contexts[pc] ==
                OpContext.InScene
            ) {
                listOf(null, blocks[pc]).map { Hall(scenes[pc], it) }
            } else {
                emptyList()
            }
        return (here + hall.flatMap { named[it].orEmpty() }).takeIf { it.isNotEmpty() }
    }
}

/** The words of a narration. */
internal val Op.told: String
    get() =
        when (this) {
            is Op.Narrate -> beats.joinToString("\n")
            is Op.Scene -> beats.joinToString("\n")
            else -> ""
        }
