package studio.kernel

/** The mutable, process-wide sink lives outside the stable model package. */
public typealias Log = studio.logging.Log

public enum class Level {
    DEBUG,
    INFO,
    WARN,
    ERROR,
}

/** Above DEBUG, both the tag and message come from this closed set of diagnostic identifiers. */
public enum class LogEvent(
    public val tag: String,
) {
    LEXICON_MISSING_KEY("Lexicon"),
    PLUGIN_APP_UNAVAILABLE("Plugin"),
}
