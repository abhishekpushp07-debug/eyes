package studio.ui.hub

import studio.services.core.consent.AppConsentStore
import studio.services.core.consent.ConsentSettings
import studio.services.core.consent.ConsentState.Declined
import studio.services.core.consent.ConsentState.Granted
import studio.services.core.consent.Purpose
import studio.services.core.consent.Purpose.Diagnostics
import studio.services.core.consent.Purpose.Usage
import studio.ui.hub.first.AgeAnswer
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
        val asked = mutableSetOf<FirstQuestion>()
        fun FirstQuestions.ask(ended: Boolean = true, signedIn: Boolean = true) =
            next(ended, signedIn, FirstQuestion.Days in asked, FirstQuestion.Cloud in asked,
                FirstQuestion.Improve in asked, minor = false)
        check(FirstQuestions().ask(ended = false) == null)
        for (expected in listOf(FirstQuestion.Days, FirstQuestion.Cloud, FirstQuestion.Improve)) {
            val visit = FirstQuestions()
            check(visit.ask() == expected)
            asked.add(expected)
            check(visit.ask() == null)
        }
        check(FirstQuestions().ask() == null)
        check(FirstQuestions().next(true, false, true, false, false, false) == FirstQuestion.Improve)
        check(FirstQuestions().next(true, true, true, false, true, false) == FirstQuestion.Cloud)
        check(FirstQuestions().next(true, true, true, true, false, true) == null)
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
        println("FirstQuestionsTest passed 18 checks")
    }
}
