package studio.apps.evidence.board

import studio.kernel.Fold

/** One already revealed, newest-first selector snapshot shared by the grid and picker. */
internal class BoardScale<K : Any>(newest: List<Pin<K>>) {
    enum class Kind { PAPER, PICTURE, MESSAGE, VOICE, OBJECT }
    class Pin<K : Any>(val key: K, val day: Int, val kind: Kind, val title: String, val description: String)
    class Day<K : Any>(val heading: Int, val cards: List<Pin<K>>)

    class View<K : Any>(val picker: List<Pin<K>>) {
        val days = buildList {
            for ((day, cards) in picker.groupBy { it.day }) add(Day(day, buildList { addAll(cards) }))
        }

        /** Call only from a composed tile with its measured pixel bounds. */
        fun <I : Any> image(pin: Pin<K>, width: Int, height: Int, decode: (K, Int, Int) -> I?): I? {
            if (width <= 0 || height <= 0 || pin !in picker) return null
            return decode(pin.key, width, height)
        }
    }

    private val all = View(buildList { addAll(newest) })
    private val postings = sortedMapOf<String, MutableSet<K>>()

    init {
        val keys = mutableSetOf<K>()
        for (pin in all.picker) {
            require(keys.add(pin.key))
            for (word in Fold.tokens(pin.title) + Fold.tokens(pin.description)) {
                postings.getOrPut(word) { mutableSetOf() }.add(pin.key)
            }
        }
    }

    /** Kinds union, word prefixes intersect. Always preserve the selector's grant order. */
    fun view(kinds: Set<Kind> = emptySet(), words: String = ""): View<K> {
        if (kinds.isEmpty() && words.isBlank()) return all
        val matches = Fold.tokens(words).distinct().map { prefix ->
            buildSet {
                for ((word, keys) in postings.tailMap(prefix)) {
                    if (!word.startsWith(prefix)) break
                    addAll(keys)
                }
            }
        }
        return View(buildList {
            for (pin in all.picker) {
                if (kinds.isNotEmpty() && pin.kind !in kinds) continue
                if (matches.all { pin.key in it }) add(pin)
            }
        })
    }
}
