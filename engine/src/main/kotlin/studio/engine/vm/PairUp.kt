package studio.engine.vm

/**
 * Gives as many rows as possible one of their [choices] that no other row has: the choice by the number of its row.
 * A row that finds all of its choices taken asks their owners to move on, so the work stays small however loose they are.
 */
internal fun pairUp(choices: List<List<Int>>): Map<Int, Int> {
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
    for (row in choices.indices) place(row, mutableSetOf())
    return owners.entries.associate { (choice, row) -> row to choice }
}
