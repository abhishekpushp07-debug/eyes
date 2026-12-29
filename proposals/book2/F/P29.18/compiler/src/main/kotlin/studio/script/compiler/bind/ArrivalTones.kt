package studio.script.compiler.bind

import studio.kernel.AppId
import studio.kernel.ContactId
import studio.kernel.Outcome
import studio.kernel.Problem
import studio.kernel.ProblemCode
import studio.kernel.Severity
import studio.kernel.SourceRef

/** Draft binding after TOML type checks and cue asset validation, before any phone installation. */
internal data class ArrivalTones(
    val contacts: Map<ContactId, String>,
    val apps: Map<AppId, String>,
    val stranger: String?,
)

internal fun SoundMap.arrivalTones(
    apps: Map<String, String> = this.apps,
    stranger: String? = this.stranger,
): Outcome<ArrivalTones> {
    val problems = mutableListOf<Problem>()
    val ref = SourceRef("sounds.toml", 1)

    fun <K : Any> bind(rows: Map<String, String>, id: (String) -> Outcome<K>): Map<K, String> =
        buildMap {
            for ((key, cue) in rows) {
                when (val checked = id(key)) {
                    is Outcome.Ok -> put(checked.value, cue)
                    is Outcome.Err -> problems += checked.problems.map { it.copy(ref = ref) }
                }
            }
        }

    val tones = ArrivalTones(bind(contacts, ContactId::of), bind(apps, AppId::of), stranger)
    // Stage aliases and beds are not playable arrival cues.
    for (cue in (contacts.values + apps.values + listOfNotNull(stranger)).distinct()) {
        if (cue.isBlank() || (cue != "none" && cue !in cues)) {
            problems += Problem(ProblemCode.BIND_CUE_UNKNOWN, Severity.ERROR, "Unknown cue $cue", ref)
        }
    }
    return if (problems.isEmpty()) Outcome.Ok(tones) else Outcome.Err(problems)
}
