package studio.ui.hub.first

enum class FirstQuestion { Days, Cloud, Improve }

// Keep one instance for the title-page visit, including recompositions and screen rotation.
class FirstQuestions {
    private var shown = false

    fun next(
        episodeOneEnded: Boolean,
        signedIn: Boolean,
        daysAskedForTitle: Boolean,
        cloudAsked: Boolean,
        improveAsked: Boolean,
        minor: Boolean
    ): FirstQuestion? {
        if (shown || !episodeOneEnded) return null
        val question = when {
            !daysAskedForTitle -> FirstQuestion.Days
            signedIn && !cloudAsked -> FirstQuestion.Cloud
            !improveAsked && !minor -> FirstQuestion.Improve
            else -> return null
        }
        shown = true
        return question
    }
}
