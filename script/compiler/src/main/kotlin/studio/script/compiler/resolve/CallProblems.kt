package studio.script.compiler.resolve

import studio.kernel.Problem
import studio.kernel.ProblemCode
import studio.kernel.Severity
import studio.kernel.SourceRef
import studio.script.model.Contact

/** What the writer reads about a call that cannot be played. */
internal object CallProblems {
    const val BUSY = "One call at a time. End the first call before the next one."
    const val NEVER_ENDS = "This call never ends. Close it with '* Voice call ended · …' on every road."
    const val GONE =
        "This answer hangs up, and below the talk goes on for everybody. End the call in every answer, " +
            "or put what follows under '% IF'."
    const val RINGS =
        "An answer can end a call and nothing else about one. Give this answer a flag and put the ring or the missed " +
            "call below the question, under '% IF'."
    const val OFF_SCREEN = "No call is open here. Was it off the screen?"

    /** With two phones and one contact for ME and a [lead], both voices of their call would be the same person. */
    fun unknown(
        ref: SourceRef,
        lead: Contact? = null,
    ): Problem {
        val issue =
            if (lead == null) {
                "Nobody in the cast can be at the other end. Use the name or an alias of one contact."
            } else {
                "${lead.name} is ME in cast.toml, and ME is whoever holds the phone. A lead who is called on another " +
                    "phone needs a contact beside ME."
            }
        return Problem(ProblemCode.SEMANTIC_CONTACT_UNKNOWN, Severity.ERROR, issue, ref)
    }

    /** It would lie over the next phone, and nobody there could end it. */
    fun handedOver(
        ref: SourceRef,
        name: String,
    ): Problem {
        val issue =
            "The call with $name is still open when the phone changes hands. End it above this line, " +
                "on every road."
        return Problem(ProblemCode.BIND_CALL_INVALID, Severity.ERROR, issue, ref)
    }
}
