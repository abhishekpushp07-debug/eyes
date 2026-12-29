package studio.surfaces.cross

/** One visibility snapshot of stable file and pin keys. A phone result may also be a bound card. */
internal class ExhibitTray<T : Any>(offered: List<T>, reachable: List<T> = emptyList()) {
    private val cards = buildList { addAll(offered) }
    val visible = buildList {
        addAll(cards)
        for (item in reachable) if (item !in cards) add(item)
    }

    init {
        require(cards.distinct().size == cards.size)
        require(reachable.distinct().size == reachable.size)
    }

    fun remaining(found: Set<T>, placed: List<T>) = buildList {
        for (key in cards) if (key !in placed) add(key)
        for (key in found) if (key in visible && key !in cards && key !in placed) add(key)
    }
}
