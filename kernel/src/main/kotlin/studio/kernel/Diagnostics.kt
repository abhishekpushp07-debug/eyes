package studio.kernel

/** The reader receives a file and a one-based line. A missing source line simply omits the frame. */
public object Diagnostics {
    private const val SINGULAR = 1
    private const val FIRST_COLUMN = 1

    private val order =
        compareBy<Problem>({ it.severity }, { it.ref?.file }, { it.ref?.line }, { it.ref?.column })

    public fun render(
        problems: List<Problem>,
        sourceReader: (String, Int) -> String? = { _, _ -> null },
    ): String =
        buildString {
            for (problem in problems.sortedWith(order)) {
                val ref = problem.ref
                if (ref != null) {
                    append(ref.file).append(':').append(ref.line)
                    ref.column?.let { append(':').append(it) }
                    append(": ")
                }
                append(problem.severity.name.lowercase()).append(' ').append(problem.code)
                append(": ").appendLine(problem.message)
                if (ref != null) frame(ref, sourceReader)
            }
            val errors = problems.count { it.severity == Severity.ERROR }
            append(count(errors, "error")).append(", ").append(count(problems.size - errors, "warning"))
        }

    private fun count(
        n: Int,
        name: String,
    ): String = if (n == SINGULAR) "1 $name" else "$n ${name}s"

    private fun StringBuilder.frame(
        ref: SourceRef,
        reader: (String, Int) -> String?,
    ) {
        if (ref.file.split('/', '\\').any { it.equals("builders", ignoreCase = true) }) {
            appendLine("[hidden: builders file]")
            return
        }
        val line = reader(ref.file, ref.line) ?: return
        appendLine(line)
        val column = ref.column ?: return
        if (column < FIRST_COLUMN) return
        for (i in line.indices) {
            if (i == column - FIRST_COLUMN) break
            append(if (line[i] == '\t') '\t' else ' ')
        }
        appendLine('^')
    }
}
