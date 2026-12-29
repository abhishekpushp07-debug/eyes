@file:Suppress("unused", "UNUSED_PARAMETER")

package java.time

class LocalDate private constructor() {
    val year: Int get() = standIn()
    val monthValue: Int get() = standIn()
    val dayOfMonth: Int get() = standIn()

    fun toEpochDay(): Long = standIn()

    companion object {
        fun of(year: Int, month: Int, day: Int): LocalDate = standIn()

        fun ofEpochDay(day: Long): LocalDate = standIn()
    }
}

class YearMonth private constructor() {
    fun isValidDay(day: Int): Boolean = standIn()

    companion object {
        fun of(year: Int, month: Int): YearMonth = standIn()
    }
}
