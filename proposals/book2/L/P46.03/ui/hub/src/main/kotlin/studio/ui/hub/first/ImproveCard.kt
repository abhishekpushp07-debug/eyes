package studio.ui.hub.first

enum class AgeAnswer { Unanswered, Adult, Under18 }

sealed interface ImproveAnswer {
    data object Minor : ImproveAnswer
    data class Choices(val usage: Boolean, val diagnostics: Boolean, val adult: Boolean) : ImproveAnswer
}

fun interface ImproveAction {
    /** False on a stale visit, a duplicate tap or a missing adult statement. */
    fun answer(card: ImproveCard, accept: Boolean): Boolean
}

data class ImproveCard(
    val usage: Boolean = false,
    val diagnostics: Boolean = false,
    val age: AgeAnswer = AgeAnswer.Unanswered
) {
    // Pure validation only. Dispatch UI events through the visit's ImproveAction.
    fun answer(accept: Boolean): ImproveAnswer? = when {
        age == AgeAnswer.Under18 -> ImproveAnswer.Minor
        !accept -> ImproveAnswer.Choices(false, false, age == AgeAnswer.Adult)
        usage && age == AgeAnswer.Unanswered -> null
        else -> ImproveAnswer.Choices(usage, diagnostics, age == AgeAnswer.Adult)
    }
}
