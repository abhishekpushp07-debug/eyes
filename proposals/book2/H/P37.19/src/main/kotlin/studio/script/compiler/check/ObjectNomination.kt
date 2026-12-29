package studio.script.compiler.check

internal data class StateEstimate(
    val bytes: Long?,
    val stillRegions: Map<String, Set<String>>,
    val requiredRegions: Set<String> = emptySet(),
    val rakingStill: String? = null,
)

internal enum class ObjectHold {
    BIND_MODEL_NOT_APPROVED,
    NO_SINGLE_THING_CITATION,
    WRITER_BRIEF_MISSING,
    COST_UNKNOWN,
    OVER_BUDGET,
    BIND_MODEL_STATE_STILLS,
    BIND_MODEL_RAKING_STILL,
    UNANSWERABLE_IN_STILLS,
}

internal data class NominationReview(val pin: String, val bytes: Long?, val hold: ObjectHold?)

// Scope every input to one title revision. A clear review never creates a binding.
internal fun reviewNomination(
    pin: String,
    citedSingleThings: Set<String>,
    writerClearedPins: Set<String>,
    ownerApprovedModels: Set<String>,
    states: List<StateEstimate>,
    heldLight: Boolean = false,
): NominationReview {
    val cost = states.fold(0L) { total, state ->
        val bytes = state.bytes ?: return@fold -1L
        if (total < 0 || bytes < 0 || bytes > Long.MAX_VALUE - total) -1L else total + bytes
    }.takeIf { it > 0 }
    val hold = when {
        pin.isBlank() || pin !in ownerApprovedModels -> ObjectHold.BIND_MODEL_NOT_APPROVED
        pin !in citedSingleThings -> ObjectHold.NO_SINGLE_THING_CITATION
        pin !in writerClearedPins -> ObjectHold.WRITER_BRIEF_MISSING
        cost == null -> ObjectHold.COST_UNKNOWN
        cost > 700_000L -> ObjectHold.OVER_BUDGET
        states.any { it.stillRegions.size < 2 || it.stillRegions.keys.any(String::isBlank) } ->
            ObjectHold.BIND_MODEL_STATE_STILLS
        heldLight && states.any { it.rakingStill !in it.stillRegions } -> ObjectHold.BIND_MODEL_RAKING_STILL
        states.any { state ->
            state.requiredRegions.any { id -> id.isBlank() || state.stillRegions.values.none { id in it } }
        } -> ObjectHold.UNANSWERABLE_IN_STILLS
        else -> null
    }
    return NominationReview(pin, cost, hold)
}

internal fun nominationReport(reviews: List<NominationReview>): String = buildString {
    val pinId = Regex("[A-Za-z][A-Za-z0-9_-]*")
    var previous: String? = null
    appendLine("# Object nominees")
    for ((pin, bytes) in reviews.sortedBy { it.pin }) {
        require(pinId.matches(pin)) { "Invalid pin ID" }
        require(pin != previous) { "Duplicate pin ID" }
        require(bytes == null || bytes > 0) { "Invalid byte estimate" }
        previous = pin
        appendLine()
        appendLine("## `$pin`")
        appendLine()
        appendLine(if (bytes == null) "Byte estimate pending." else "Estimated cost is $bytes bytes.")
        appendLine("Nothing may be modelled until the owner approves this pin in `approvals.toml`.")
        appendLine()
        appendLine("- What does the reverse side show?")
        appendLine("- How much of anything it was attached to may be shown?")
        appendLine("- May the player handle it at all?")
    }
}
