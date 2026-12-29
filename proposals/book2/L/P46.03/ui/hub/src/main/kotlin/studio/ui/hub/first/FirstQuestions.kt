package studio.ui.hub.first

enum class FirstQuestion { Days, Cloud, Improve }

enum class AskResult { AlreadyAsked, Recorded, Unavailable }

// Retain the owner across visits. All operations run synchronously on the settings writer.
class FirstQuestions {
    private class Visit {
        var shown: FirstQuestion? = null
        var selecting = false
    }

    private var current: Visit? = Visit()

    fun enter() {
        current = Visit()
    }

    fun leave() {
        current = null
    }

    /** Capture once on display. Both buttons and dismissal use this same visit. */
    fun bindImprove(record: (ImproveAnswer) -> Unit): ImproveAction? {
        val visit = current ?: return null
        if (visit.shown != FirstQuestion.Improve) return null
        return ImproveAction { card, accept ->
            if (current !== visit) return@ImproveAction false
            val answer = card.answer(accept) ?: return@ImproveAction false
            leave()
            record(answer)
            true
        }
    }

    // The settings writer atomically records an unseen prompt. Null title means app scope.
    fun <T : Any> next(
        title: T,
        episodeOneEnded: Boolean,
        signedIn: Boolean,
        minor: Boolean,
        recordOnce: (FirstQuestion, T?) -> AskResult
    ): FirstQuestion? {
        val visit = current ?: return null
        if (visit.shown != null || visit.selecting || !episodeOneEnded) return null
        visit.selecting = true
        try {
            for (question in FirstQuestion.entries) {
                val scope = when (question) {
                    FirstQuestion.Days -> title
                    FirstQuestion.Cloud -> if (signedIn) null else continue
                    FirstQuestion.Improve -> if (!minor) null else continue
                }
                val result = recordOnce(question, scope)
                if (current !== visit) return null
                when (result) {
                    AskResult.AlreadyAsked -> continue
                    AskResult.Unavailable -> return null
                    AskResult.Recorded -> {
                        visit.shown = question
                        return question
                    }
                }
            }
            return null
        } finally {
            visit.selecting = false
        }
    }
}
