package studio.ui.phone.shell

/** Latest delivery wins for a repeated sequence, and the newest row orders its entire group. */
internal fun <N, C : Any> shadeGroups(
    notices: List<N>,
    focus: C?,
    seq: (N) -> Long,
    context: (N) -> C,
): List<List<N>> =
    notices
        .associateBy(seq)
        .values
        .filter { context(it) != focus }
        .sortedByDescending(seq)
        .groupBy(context)
        .values
        .toList()
