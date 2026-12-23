package studio.kernel

/** A conjunction in script order. Both construction paths retain an immutable snapshot. */
@ConsistentCopyVisibility
public data class FlagExpr private constructor(
    val terms: List<Term>,
) {
    public constructor(terms: Collection<Term>) : this(buildList(terms.size) { addAll(terms) })

    public data class Term(
        val flag: FlagId,
        val negated: Boolean,
    )

    public val flags: Set<FlagId>
        get() = buildSet { terms.mapTo(this) { it.flag } }

    public fun holds(flags: Set<FlagId>): Boolean = terms.all { (it.flag in flags) != it.negated }

    override fun toString(): String =
        buildString {
            for (term in terms) {
                if (term.negated) {
                    append('-')
                } else if (isNotEmpty()) {
                    append('+')
                }
                append(term.flag.value)
            }
        }

    public companion object {
        private val name = Regex("[A-Z0-9_]+")

        public fun parse(raw: String): Outcome<FlagExpr> {
            if (raw.isEmpty()) return syntaxError()
            val seen = mutableMapOf<FlagId, Boolean>()
            var contradiction: FlagId? = null
            val terms =
                buildList {
                    var offset = raw.indices.first
                    while (offset < raw.length) {
                        val sign = raw[offset]
                        if (sign == '-' || sign == '+') offset++
                        val match = name.matchAt(raw, offset) ?: return syntaxError()
                        val flag = FlagId(match.value)
                        val negated = sign == '-'
                        val previous = seen.put(flag, negated)
                        if (previous != null && previous != negated) contradiction = flag
                        add(Term(flag, negated))
                        offset += match.value.length
                    }
                }
            return if (contradiction == null) {
                Outcome.Ok(FlagExpr(terms))
            } else {
                invalid(
                    ProblemCode.SEMANTIC_BRANCH_UNSATISFIABLE,
                    "Flag $contradiction is both required and forbidden",
                )
            }
        }

        private fun syntaxError(): Outcome.Err =
            invalid(ProblemCode.PARSE_FLAG_EXPR, "Expected flag names joined by + or -")

        private fun invalid(
            code: ProblemCode,
            message: String,
        ): Outcome.Err = Outcome.Err(listOf(Problem(code, Severity.ERROR, message)))
    }
}
