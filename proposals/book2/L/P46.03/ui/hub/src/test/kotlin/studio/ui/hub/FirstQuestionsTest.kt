package studio.ui.hub

import studio.services.core.consent.AppConsentStore
import studio.services.core.consent.ConsentSettings
import studio.services.core.consent.ConsentState.Declined
import studio.services.core.consent.ConsentState.Granted
import studio.services.core.consent.Purpose
import studio.services.core.consent.Purpose.Diagnostics
import studio.services.core.consent.Purpose.Usage
import studio.ui.hub.first.AgeAnswer
import studio.ui.hub.first.AskResult
import studio.ui.hub.first.FirstQuestion
import studio.ui.hub.first.FirstQuestions
import studio.ui.hub.first.ImproveAnswer
import studio.ui.hub.first.ImproveCard

object FirstQuestionsTest {
    private fun submit(card: ImproveCard, accept: Boolean = true): AppConsentStore {
        val store = AppConsentStore(ConsentSettings(), { 1 }, { 12 }) {}
        when (val answer = checkNotNull(card.answer(accept))) {
            ImproveAnswer.Minor -> store.answerMinor()
            is ImproveAnswer.Choices -> {
                if (answer.usage) store.grant(Usage, answer.adult) else store.decline(Usage)
                if (answer.diagnostics) store.grant(Diagnostics, answer.adult) else store.decline(Diagnostics)
            }
        }
        return store
    }

    @JvmStatic fun main(args: Array<String>) {
        val asked = mutableSetOf<Pair<FirstQuestion, Int?>>()
        var available = true
        var attempts = 0
        fun FirstQuestions.ask(
            title: Int = 1,
            ended: Boolean = true,
            signedIn: Boolean = true,
            minor: Boolean = false
        ) = next(title, ended, signedIn, minor) { question, scope ->
            attempts++
            when {
                !available -> AskResult.Unavailable
                asked.add(question to scope) -> AskResult.Recorded
                else -> AskResult.AlreadyAsked
            }
        }

        check(FirstQuestions().ask(ended = false) == null && attempts == 0)
        for (expected in listOf(FirstQuestion.Days, FirstQuestion.Cloud, FirstQuestion.Improve)) {
            val visit = FirstQuestions()
            check(visit.ask() == expected)
            val before = attempts
            check(visit.ask() == null && attempts == before)
        }
        check(FirstQuestions().ask() == null)
        check(asked == setOf(FirstQuestion.Days to 1, FirstQuestion.Cloud to null, FirstQuestion.Improve to null))
        check(FirstQuestions().ask(title = 2, ended = false) == null)
        check(FirstQuestions().ask(title = 2) == FirstQuestion.Days)
        check(FirstQuestions().ask(title = 2) == null)

        asked.clear()
        val interrupted = FirstQuestions()
        available = false
        val before = attempts
        check(interrupted.ask() == null && attempts == before + 1 && asked.isEmpty())
        available = true
        check(interrupted.ask() == FirstQuestion.Days)
        check(FirstQuestions().ask(signedIn = false, minor = true) == null)
        check(FirstQuestions().ask(signedIn = false) == FirstQuestion.Improve)
        check(FirstQuestions().ask() == FirstQuestion.Cloud)
        check(FirstQuestions().ask() == null)
        val off = ImproveCard()
        check(!off.usage && !off.diagnostics)
        val left = submit(off)
        check(Purpose.entries.all { left.state(it) == Declined })
        val both = ImproveCard(usage = true, diagnostics = true)
        check(both.answer(true) == null)
        val declined = submit(both, accept = false)
        check(Purpose.entries.all { declined.state(it) == Declined })
        val diagnostic = submit(off.copy(diagnostics = true))
        check(diagnostic.state(Usage) == Declined && diagnostic.state(Diagnostics) is Granted)
        val accepted = submit(both.copy(age = AgeAnswer.Adult))
        check(Purpose.entries.all { accepted.state(it) is Granted })
        val minor = submit(both.copy(age = AgeAnswer.Under18))
        check(minor.minor && Purpose.entries.all { minor.state(it) == Declined })
        println("FirstQuestionsTest passed 25 checks")
    }
}
