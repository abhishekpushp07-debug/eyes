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
        val check = revisionCheck(baseline.id, baseline.revision, current) { name ->
            witness = requireNotNull(preflight(name))
            object : RevisionInputs by witness {
                override fun resolve(tag: String): Pair<DiffSince.Revision, DiffSince.Revision>? {
                    val source = witness.resolve(tag) ?: return null
                    // Use one pinned resolution for both comparisons.
                    fun freeze(input: DiffSince.Revision): DiffSince.Revision {
                        val episodes = input.episodes
                        val count = episodes.size
                        fun rows() = buildList {
                            for (row in episodes) {
                                require(size < count)
                                add(row)
                            }
                        }
                        val snapshot = rows()
                        require(snapshot.size == count && episodes.size == count && snapshot == rows())
                        return input.copy(episodes = snapshot)
                    }
                    val pair = freeze(source.first) to freeze(source.second)
                    projection = DiffSince { pair }.project(tag, baseline.revision, current) ?: return null
                    return pair
                }
            }
        }
        // The pinned Doctor line is a veto only. A changing nested pack could yield two different breaks.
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
