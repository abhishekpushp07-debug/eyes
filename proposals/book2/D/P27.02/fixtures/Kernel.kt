package studio.kernel

@JvmInline value class ThreadId(val value: String)
@JvmInline value class AppId(val value: String)
@JvmInline value class TitleId(val value: String)
@JvmInline value class ContactId(val value: String)
enum class Severity { WARNING }
enum class ProblemCode { SEMANTIC_THREAD_PREFIX_UNKNOWN }
data class Problem(val code: ProblemCode, val severity: Severity, val message: String)
data class Checked<T>(val value: T, val warnings: List<Problem> = emptyList())
