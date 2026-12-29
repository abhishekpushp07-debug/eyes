package studio.engine.vm

/**
 * Gives every row one of its [choices] that no other row has, or null when that cannot be. A row that finds all of its
 * choices taken asks their owners to move on, so the work stays small however loosely the rows are declared.
 */
internal fun pairUp(choices: List<List<Int>>): List<Int>? {
    val owners = mutableMapOf<Int, Int>()

    fun place(
        row: Int,
        asked: MutableSet<Int>,
    ): Boolean {
        val found =
            choices[row].firstOrNull { choice ->
                asked.add(choice) && owners[choice]?.let { place(it, asked) } != false
            } ?: return false
        owners[found] = row
        return true
    }
    if (!choices.indices.all { place(it, mutableSetOf()) }) return null
    return owners.entries.sortedBy { it.value }.map { it.key }
}
