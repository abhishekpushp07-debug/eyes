package studio.script.compiler.bind

/** The caller supplies all resolved list choices, including duplicates, from one lowered graph. */
internal object ContinuesBinding {
    data class Site<T : Any>(val anchor: String, val pc: Int, val lists: ListsBinding.Bound<T>)

    /** On success the previous choice supplies the option-to-row mapping for either answer path. */
    fun <T : Any> bind(
        order: DeliveryOrder,
        sites: List<Site<T>>,
        continues: String,
        current: String,
    ): ListsBinding.Result<T> {
        val first = sites.singleOrNull { it.anchor == continues }
        val next = sites.singleOrNull { it.anchor == current }
        if (first == null || next == null || continues.isBlank() || current.isBlank()) {
            return ListsBinding.Invalid("BIND_CONTINUES_ANCHOR")
        }
        if (first.lists.columns != next.lists.columns) return ListsBinding.Invalid("BIND_CONTINUES_COLUMNS")
        if (!order.alwaysBefore(first.pc, next.pc)) return ListsBinding.Invalid("BIND_CONTINUES_ORDER")
        return first.lists
    }
}
