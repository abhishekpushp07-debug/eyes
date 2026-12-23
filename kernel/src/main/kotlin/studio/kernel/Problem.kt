package studio.kernel

public enum class ProblemCode {
    ID_INVALID,
}

public enum class Severity {
    ERROR,
    WARNING,
}

public data class Problem(
    val code: ProblemCode,
    val severity: Severity,
    val message: String,
)
