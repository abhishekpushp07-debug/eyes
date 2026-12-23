package studio.kernel

/** Codes are stable across locale changes. The prefix identifies the component that owns the diagnostic. */
public enum class ProblemCode {
    ID_INVALID,
    PARSE_TIME,
    PARSE_FLAG_EXPR,
    PARSE_QUOTE_UNBALANCED,
    SEMANTIC_PIN_UNDEFINED,
    SEMANTIC_CLOCK_BACK,
    SEMANTIC_BRANCH_UNSATISFIABLE,
    BIND_DUPLICATE_KEY,
    PACK_ENGINE_TOO_OLD,
    SAVE_FORMAT_UNSUPPORTED,
    ENGINE_INVALID_ACTION,
    SEMANTIC_DUPLICATE_ID,
    SEMANTIC_CAST_ME,
    SEMANTIC_DUPLICATE_ALIAS,
    SEMANTIC_CONTACT_NAME,
    SEMANTIC_TYPING_RANGE,
    SEMANTIC_THREAD_PREFIX_UNKNOWN,
    SEMANTIC_PATTERN_INVALID,
    SEMANTIC_METER_RANGE,
    SEMANTIC_APP_UNKNOWN,
    SEMANTIC_TOKEN_UNKNOWN,
    SEMANTIC_BATTERY_RANGE,
    SEMANTIC_PACING_RANGE,
    ASSET_MISSING,
}

public enum class Severity {
    ERROR,
    WARNING,
}

public data class Problem(
    val code: ProblemCode,
    val severity: Severity,
    val message: String,
    val ref: SourceRef? = null,
)
