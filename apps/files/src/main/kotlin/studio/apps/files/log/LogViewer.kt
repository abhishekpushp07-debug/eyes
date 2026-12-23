package studio.apps.files.log

/** Selection uses original row numbers, including rows that are outside the rendered viewport. */
internal class LogViewer<T : Comparable<T>>(
    times: List<T>,
) {
    private val rows = times.toList()
    var first: Int? = null
        private set
    var second: Int? = null
        private set

    fun select(number: Int) {
        if (number !in FIRST..rows.size) {
            first = null
            second = null
            return
        }
        val prior = first
        if (prior != null && second == null && (prior == number.inc() || number == prior.inc())) {
            first = minOf(prior, number)
            second = maxOf(prior, number)
        } else {
            first = number
            second = null
        }
    }

    fun gap(): Pair<T, T>? {
        val from = rows[(first ?: return null).dec()]
        val to = rows[(second ?: return null).dec()]
        return minOf(from, to) to maxOf(from, to)
    }

    private companion object {
        const val FIRST = 1
    }
}
