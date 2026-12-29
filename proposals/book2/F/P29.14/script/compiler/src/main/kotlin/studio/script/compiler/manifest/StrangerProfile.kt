package studio.script.compiler.manifest

import studio.kernel.Outcome
import studio.kernel.Problem
import studio.kernel.ProblemCode
import studio.kernel.Severity
import studio.kernel.SourceRef
import studio.script.model.StrangerPolicy

/** Validate the decoded phone field and its resolved lexicon value at the source field. */
internal fun strangerProfile(mode: String?, line: String?, ref: SourceRef): Outcome<StrangerPolicy> {
    fun reject(message: String) =
        Outcome.Err(listOf(Problem(ProblemCode.PARSE_VALUE_INVALID, Severity.ERROR, message, ref)))

    return when (mode) {
        null, "disabled" -> Outcome.Ok(StrangerPolicy.Disabled)
        "hidden" -> Outcome.Ok(StrangerPolicy.Hidden)
        "refused" -> {
            val refusal = StrangerPolicy.Refused.from(line) ?: return reject("MANIFEST_STRANGER_LINE_MISSING")
            Outcome.Ok(refusal)
        }
        else -> reject("MANIFEST_STRANGER_POLICY_INVALID")
    }
}
