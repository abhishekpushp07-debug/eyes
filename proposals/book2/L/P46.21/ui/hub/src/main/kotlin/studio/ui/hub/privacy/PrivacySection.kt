package studio.ui.hub.privacy

import studio.services.core.consent.AppConsentStore
import studio.services.core.consent.ConsentState.Granted
import studio.services.core.consent.Purpose
import studio.services.core.consent.Purpose.Diagnostics
import studio.services.core.consent.Purpose.Usage
import studio.services.core.telemetry.BatchId
import studio.services.core.telemetry.BatchQueue
import studio.services.core.telemetry.ForgetRequest
import studio.ui.hub.first.AgeAnswer

// Bind to the settings writer. Read fresh after each action and discard the previous view.
class PrivacySection(
    private val consent: AppConsentStore,
    private val queue: BatchQueue,
    private val forget: ForgetRequest,
    private val ageAnswer: () -> AgeAnswer,
    private val lastFinished: () -> BatchId?,
    val openPolicy: () -> Unit
) {
    data class Switch(val purpose: Purpose, val enabled: Boolean, val explanation: String)

    data class View(
        val age: AgeAnswer,
        val switches: List<Switch>,
        val restriction: String?,
        val deletionPending: Boolean,
        val preview: List<String>?,
        val deletionNote: String = "Deleting reports cannot undo totals already counted."
    )

    private fun age(): AgeAnswer {
        if (consent.minor) return AgeAnswer.Under18
        val answer = ageAnswer()
        if (consent.minor) return AgeAnswer.Under18
        if (answer == AgeAnswer.Under18) consent.answerMinor()
        return answer
    }

    fun view(showExample: Boolean = false): View {
        val initial = age()
        val grant = if (showExample && initial == AgeAnswer.Adult && !forget.pending) {
            consent.state(Usage) as? Granted
        } else null
        // Resolving the last episode may retire this grant or start deletion.
        val id = if (grant != null) lastFinished() else null
        // Reading the queue can cross a terms change. Recheck the grant before rendering its bytes.
        val body = if (id != null && !forget.pending && consent.state(Usage) === grant) {
            queue.body(Usage, id)
        } else null
        var diagnostics = consent.state(Diagnostics) as? Granted
        var usage = consent.state(Usage) as? Granted
        var answer = if (initial == AgeAnswer.Under18) initial else age()
        // An age lookup can cross a terms change. A resulting purge can change age
        // or the other terms. Each repeat drops at least one of the two grants.
        while (answer != AgeAnswer.Under18) {
            val nextUsage = usage?.takeIf { consent.state(Usage) === it }
            val nextDiagnostics = diagnostics?.takeIf { consent.state(Diagnostics) === it }
            if (usage === nextUsage && diagnostics === nextDiagnostics) break
            usage = nextUsage
            diagnostics = nextDiagnostics
            answer = age()
        }
        if (answer == AgeAnswer.Under18) {
            return View(answer, emptyList(), "Sharing is off because you are under 18.", forget.pending, null)
        }
        val switches = listOf(
            Switch(Usage, usage != null, "Share episode progress and choices by number to improve play."),
            Switch(Diagnostics, diagnostics != null, "Share technical crash details to help fix errors.")
        )
        val preview = if (id != null && body != null && usage === grant && answer == AgeAnswer.Adult && !forget.pending) {
            fieldsForDisplay(id, body)
        } else null
        return View(answer, switches, null, forget.pending, preview)
    }

    fun setSharing(purpose: Purpose, enabled: Boolean) {
        val answer = age()
        if (answer == AgeAnswer.Under18) return
        if (enabled) consent.grant(purpose, answer == AgeAnswer.Adult) else consent.decline(purpose)
    }

    fun deleteReports() {
        forget.request()
    }
}
