package studio.script.cli

/** Read-only builder review. Neither a successful check nor an index authorizes dispatch. */
internal fun builderHandoff(
    title: String,
    current: Handoff.Revision,
    preflight: (String) -> RevisionInputs?,
    inventory: (Handoff.Audience) -> Handoff.Inputs?,
): Handoff.Index? {
    val baseline = current.lastTag ?: return null
    var projection: DiffSince.Projection<Handoff.Revision>? = null
    lateinit var witness: RevisionInputs
    fun live() = current.active && baseline.revision.active &&
        witness.occurrence === current && witness.current() && witness.occurrence === current &&
        current.active && baseline.revision.active
    val handoff = Handoff(current) { audience ->
        val check = revisionCheck(baseline.id, baseline.revision, current, { projection = it }) { name ->
            requireNotNull(preflight(name)).also { witness = it }
        }
        // Doctor and the index consume the same typed result. Status and warning may only veto it.
        var warning = false
        val status = check.run(listOf(title)) { if (it == "Doctor | warn | ${Handoff.signature}") warning = true }
        if (status != 0 || projection?.seasonBreak != warning) return@Handoff null
        if (!live()) {
            current.retire()
            return@Handoff null
        }
        inventory(audience)
    }
    val index = handoff.index(listOf("--to", "builder"), witness = ::live) ?: return null
    val diff = projection ?: return null
    return index.takeIf {
        it.seasonBreak == diff.seasonBreak &&
            it.lists[Handoff.Kind.CHANGED_SCRIPTS] == diff.changedScripts && it.removedScripts == diff.removedScripts
    }
}
