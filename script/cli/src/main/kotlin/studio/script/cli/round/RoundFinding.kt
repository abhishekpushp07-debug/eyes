package studio.script.cli.round

/** Who can clear what stands in the way of a round. */
internal enum class Clears(
    val says: String,
) {
    OWNER("the owner"),
    WRITER("the writer"),
    TRANSLATOR("a translator"),
    US("the studio"),
}

/** What is looked at before a round, in the order in which it is told. */
internal enum class RoundPart(
    val says: String,
) {
    ROBOTS("robots"),
    CORRECTIONS("corrections"),
    PLACEHOLDERS("placeholders"),
    LANGUAGES("languages"),
    LATER("later episodes"),
    RELEASE("the release"),
    DOORS("doors"),
    DAYS("days"),
}

/** One thing that stands in the way: what and where it is, in one sentence, and who can clear it. */
internal data class RoundFinding(
    val clears: Clears,
    val says: String,
)

/** What came out for one part of a round. "Not run" is an answer of its own, because it is never the same as "fine". */
internal sealed interface RoundAnswer {
    val part: RoundPart

    /** Without a finding this part is clear. */
    data class Ran(
        override val part: RoundPart,
        val findings: List<RoundFinding>,
    ) : RoundAnswer

    /** [clears] can have it run. Until then it stands in the way like a finding. */
    data class NotRun(
        override val part: RoundPart,
        val clears: Clears,
        val why: String,
    ) : RoundAnswer
}
