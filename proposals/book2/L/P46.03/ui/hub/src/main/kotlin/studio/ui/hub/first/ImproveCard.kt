package studio.ui.hub.first

enum class AgeAnswer { Unanswered, Adult, Under18 }

sealed interface ImproveAnswer {
    data object Minor : ImproveAnswer
    data class Choices(val usage: Boolean, val diagnostics: Boolean, val adult: Boolean) : ImproveAnswer
}

data class ImproveCard(
    val usage: Boolean = false,
    val diagnostics: Boolean = false,
    val age: AgeAnswer = AgeAnswer.Unanswered
) {
    // The host dispatches this intent on the settings writer. Null leaves the question open.
    fun answer(accept: Boolean): ImproveAnswer? = when {
        age == AgeAnswer.Under18 -> ImproveAnswer.Minor
        !accept -> ImproveAnswer.Choices(false, false, age == AgeAnswer.Adult)
        usage && age == AgeAnswer.Unanswered -> null
        else -> ImproveAnswer.Choices(usage, diagnostics, age == AgeAnswer.Adult)
    }
}
