package studio.ui.hub.first

enum class FirstQuestion { Days, Cloud, Improve }

enum class AskResult { AlreadyAsked, Recorded, Unavailable }

// Retain one instance per title-page visit, including recompositions and screen rotation.
class FirstQuestions {
    private var shown = false

    // The settings writer atomically records an unseen prompt. Null title means app scope.
    fun <T : Any> next(
        title: T,
        episodeOneEnded: Boolean,
        signedIn: Boolean,
        minor: Boolean,
        recordOnce: (FirstQuestion, T?) -> AskResult
    ): FirstQuestion? {
        if (shown || !episodeOneEnded) return null
        for (question in FirstQuestion.entries) {
            val scope = when (question) {
                FirstQuestion.Days -> title
                FirstQuestion.Cloud -> if (signedIn) null else continue
                FirstQuestion.Improve -> if (!minor) null else continue
            }
            when (recordOnce(question, scope)) {
                AskResult.AlreadyAsked -> continue
                AskResult.Unavailable -> return null
                AskResult.Recorded -> {
                    shown = true
                    return question
                }
            }
        }
        return null
    }
}
