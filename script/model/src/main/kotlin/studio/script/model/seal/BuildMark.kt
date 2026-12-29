package studio.script.model.seal

/**
 * Which invitation a build belongs to. A mark is random and means nothing by itself: the name behind it stands only in
 * the owner's private book, never in a build, a report or a repository.
 */
@JvmInline
public value class BuildMark private constructor(
    public val value: String,
) {
    /** As a person reads it aloud: `K7QF-2M9X`. */
    public val shown: String get() = Signs.grouped(value)

    override fun toString(): String = shown

    public companion object {
        public const val LENGTH: Int = 8

        /** Small letters, spaces, dashes, O for 0 and I or L for 1 are read kindly. Anything else is no mark. */
        public fun of(raw: String): BuildMark? =
            Signs.clean(raw).takeIf { it.length == LENGTH && Signs.known(it) }?.let(::BuildMark)

        /** The caller brings [LENGTH] random bytes: this module makes no randomness of its own. */
        public fun create(random: ByteArray): BuildMark = BuildMark(Signs.write(random, LENGTH))
    }
}
