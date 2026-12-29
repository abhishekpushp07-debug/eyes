package studio.kernel

internal const val MAX_SLUG_LENGTH: Int = 48
private val slug = Regex("[a-z0-9]+(?:-[a-z0-9]+)*")
private val pin = Regex("[A-Za-z][A-Za-z0-9_-]{0,23}")
private val flag = Regex("[A-Z0-9_]+")

private fun String.isSlug(): Boolean = length <= MAX_SLUG_LENGTH && slug.matches(this)

private inline fun <T> id(
    raw: String,
    valid: Boolean,
    wrap: (String) -> T,
): Outcome<T> =
    if (valid) {
        Outcome.Ok(wrap(raw))
    } else {
        Outcome.Err(listOf(Problem(ProblemCode.ID_INVALID, Severity.ERROR, "Invalid identifier")))
    }

@JvmInline
public value class TitleId(
    public val value: String,
) {
    override fun toString(): String = value

    public companion object {
        public fun of(raw: String): Outcome<TitleId> = id(raw, raw.isSlug(), ::TitleId)
    }
}

@JvmInline
public value class SeasonId(
    public val value: String,
) {
    override fun toString(): String = value

    public companion object {
        public fun of(raw: String): Outcome<SeasonId> = id(raw, raw.isSlug(), ::SeasonId)
    }
}

@JvmInline
public value class EpisodeId(
    public val value: String,
) {
    override fun toString(): String = value

    public companion object {
        public fun of(raw: String): Outcome<EpisodeId> = id(raw, raw.isSlug(), ::EpisodeId)
    }
}

@JvmInline
public value class ThreadId(
    public val value: String,
) {
    override fun toString(): String = value

    public companion object {
        public fun of(raw: String): Outcome<ThreadId> = id(raw, raw.isSlug(), ::ThreadId)
    }
}

@JvmInline
public value class ContactId(
    public val value: String,
) {
    override fun toString(): String = value

    public companion object {
        public fun of(raw: String): Outcome<ContactId> = id(raw, raw.isSlug(), ::ContactId)
    }
}

@JvmInline
public value class PinId(
    public val value: String,
) {
    override fun toString(): String = value

    public companion object {
        public fun of(raw: String): Outcome<PinId> = id(raw, pin.matches(raw), ::PinId)
    }
}

@JvmInline
public value class FlagId(
    public val value: String,
) {
    override fun toString(): String = value

    public companion object {
        public fun of(raw: String): Outcome<FlagId> = id(raw, flag.matches(raw), ::FlagId)
    }
}

@JvmInline
public value class MeterId(
    public val value: String,
) {
    override fun toString(): String = value

    public companion object {
        public fun of(raw: String): Outcome<MeterId> = id(raw, raw.isSlug(), ::MeterId)
    }
}

@JvmInline
public value class AssetId(
    public val value: String,
) {
    override fun toString(): String = value

    public companion object {
        public fun of(raw: String): Outcome<AssetId> = id(raw, raw.isSlug(), ::AssetId)
    }
}

@JvmInline
public value class AppId(
    public val value: String,
) {
    override fun toString(): String = value

    public companion object {
        public fun of(raw: String): Outcome<AppId> = id(raw, raw.isSlug(), ::AppId)
    }
}

@JvmInline
public value class CardId(
    public val value: String,
) {
    override fun toString(): String = value

    public companion object {
        public fun of(raw: String): Outcome<CardId> = id(raw, raw.isSlug(), ::CardId)
    }
}

@JvmInline
public value class PlaceId(
    public val value: String,
) {
    override fun toString(): String = value

    public companion object {
        public fun of(raw: String): Outcome<PlaceId> = id(raw, raw.isSlug(), ::PlaceId)
    }
}

@JvmInline
public value class PhoneId(
    public val value: String,
) {
    override fun toString(): String = value

    public companion object {
        public fun of(raw: String): Outcome<PhoneId> = id(raw, raw.isSlug(), ::PhoneId)
    }
}

@JvmInline
public value class FactId(
    public val value: String,
) {
    override fun toString(): String = value

    public companion object {
        public fun of(raw: String): Outcome<FactId> = id(raw, raw.isSlug(), ::FactId)
    }
}

@JvmInline
public value class EndingId(
    public val value: String,
) {
    override fun toString(): String = value

    public companion object {
        public fun of(raw: String): Outcome<EndingId> = id(raw, raw.isSlug(), ::EndingId)
    }
}
