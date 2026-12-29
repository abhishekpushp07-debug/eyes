package studio.ui.hub

import studio.services.core.consent.AppConsentStore
import studio.services.core.consent.ConsentSettings
import studio.services.core.consent.ConsentSnapshot
import studio.services.core.consent.ConsentState.Declined
import studio.services.core.consent.ConsentState.Granted
import studio.services.core.consent.ConsentState.Unknown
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
    private var checks = 0

    private fun expect(condition: Boolean) {
        check(condition)
        checks++
    }

    private fun FirstQuestions.showImprove() {
        val shown = next(1, true, false, false) { question, _ ->
            if (question == FirstQuestion.Improve) AskResult.Recorded else AskResult.AlreadyAsked
        }
        expect(shown == FirstQuestion.Improve)
    }

    private fun submit(card: ImproveCard, accept: Boolean = true): AppConsentStore {
        val store = AppConsentStore(ConsentSettings(), { 1 }, { 12 }) {}
        val questions = FirstQuestions()
        questions.showImprove()
        val action = checkNotNull(questions.bindImprove(store::record))
        expect(action.answer(card, accept))
        return store
    }

    private fun staleAnswers() {
        val purged = mutableListOf<Purpose>()
        val store = AppConsentStore(ConsentSettings(), { 1 }, { 12 }) { purged.add(it) }
        val questions = FirstQuestions()
        val adult = ImproveCard(true, true, AgeAnswer.Adult)
        val minor = adult.copy(age = AgeAnswer.Under18)
        expect(questions.bindImprove(store::record) == null)
        questions.showImprove()
        val old = checkNotNull(questions.bindImprove(store::record))
        questions.enter()
        // Simulate a fresh settings scope on the same title.
        questions.showImprove()
        val fresh = checkNotNull(questions.bindImprove(store::record))
        val duplicate = checkNotNull(questions.bindImprove(store::record))
        expect(!old.answer(adult, true))
        expect(!old.answer(adult, false))
        expect(!old.answer(minor, true))
        expect(!fresh.answer(adult.copy(age = AgeAnswer.Unanswered), true))
        expect(!store.minor && Purpose.entries.all { store.state(it) == Unknown } && purged.isEmpty())
        expect(fresh.answer(adult, true))
        expect(!duplicate.answer(minor, true) && !fresh.answer(adult, false))
        questions.enter()
        questions.showImprove()
        val departed = checkNotNull(questions.bindImprove(store::record))
        questions.leave()
        expect(!departed.answer(minor, false))
        expect(questions.next(1, true, true, false) { _, _ -> error("departed") } == null)
        expect(!store.minor && Purpose.entries.all { store.state(it) == Granted(1, 12) } && purged.isEmpty())
    }

    private fun interruptedSelection() {
        val questions = FirstQuestions()
        val stale = questions.next(1, true, true, false) { _, _ ->
            expect(questions.next(1, true, true, false) { _, _ -> error("nested") } == null)
            questions.enter()
            questions.showImprove()
            AskResult.Recorded
        }
        expect(stale == null)
        val action = checkNotNull(questions.bindImprove { error("write failed") })
        val failed = runCatching { action.answer(ImproveCard(), false) }.exceptionOrNull()
        expect(failed is IllegalStateException && failed.message == "write failed")
        expect(!action.answer(ImproveCard(), false))
    }

    private fun retireWithConsent() {
        var writes = 0
        val settings = ConsentSettings(ConsentSnapshot()) { writes++ }
        val store = AppConsentStore(settings, { 1 }, { 12 }) { error("stale purge") }
        store.recordChoices(true, true, true)
        val grants = Purpose.entries.associateWith(store::state)
        val questions = FirstQuestions()
        questions.showImprove()
        val old = checkNotNull(questions.bindImprove(store::record))
        val before = writes
        questions.leave()
        store.invalidatePendingWork()
        for ((purpose, grant) in grants) {
            expect(grant is Granted && store.state(purpose) == grant && store.state(purpose) !== grant)
        }
        for (accept in listOf(false, true)) for (age in AgeAnswer.entries) {
            expect(!old.answer(ImproveCard(true, true, age), accept))
        }
        expect(writes == before && !store.minor)
        expect(questions.bindImprove(store::record) == null)
    }

    private fun interruptedRecordOnce() {
        for (prompt in FirstQuestion.entries) for (committed in listOf(false, true)) {
            val questions = FirstQuestions()
            val asked = FirstQuestion.entries.takeWhile { it != prompt }.toMutableSet()
            val failure = IllegalStateException("record interrupted")
            val result = runCatching {
                questions.next(1, true, true, false) { question, _ ->
                    if (question != prompt) return@next AskResult.AlreadyAsked
                    if (committed) asked.add(question)
                    throw failure
                }
            }
            expect(result.exceptionOrNull() === failure)
            expect(questions.next(1, true, true, false) { _, _ -> error("uncertain write") } == null)
            expect(questions.bindImprove { error("interrupted") } == null)
            questions.enter()
            val expected = FirstQuestion.entries.firstOrNull { it !in asked }
            expect(questions.next(1, true, true, false) { question, _ ->
                if (asked.add(question)) AskResult.Recorded else AskResult.AlreadyAsked
            } == expected)
        }

        val questions = FirstQuestions()
        val failure = IllegalStateException("replaced")
        val result = runCatching {
            questions.next(1, true, true, false) { _, _ ->
                questions.enter()
                questions.showImprove()
                throw failure
            }
        }
        expect(result.exceptionOrNull() === failure)
        expect(questions.bindImprove {}?.answer(ImproveCard(), false) == true)
    }

    private fun interruptedAnswer() {
        var disk = ConsentSnapshot()
        var failGrant = false
        fun open() = AppConsentStore(ConsentSettings(disk) {
            if (failGrant && it.usage.state is Granted) error("grant interrupted")
            disk = it
        }, { 1 }, { 12 }) {}
        val store = open()
        store.grant(Diagnostics, false)
        val questions = FirstQuestions()
        questions.showImprove()
        val action = checkNotNull(questions.bindImprove(store::record))
        val card = ImproveCard(usage = true, age = AgeAnswer.Adult)
        failGrant = true
        expect(runCatching { action.answer(card, true) }.exceptionOrNull()?.message == "grant interrupted")
        failGrant = false
        expect(!action.answer(card, true))
        val next = open()
        expect(next.state(Diagnostics) == Declined && next.state(Usage) == Unknown)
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

        expect(FirstQuestions().ask(ended = false) == null && attempts == 0)
        for (expected in listOf(FirstQuestion.Days, FirstQuestion.Cloud, FirstQuestion.Improve)) {
            val visit = FirstQuestions()
            expect(visit.ask() == expected)
            if (expected != FirstQuestion.Improve) expect(visit.bindImprove { error("wrong prompt") } == null)
            val before = attempts
            expect(visit.ask() == null && attempts == before)
        }
        expect(FirstQuestions().ask() == null)
        expect(asked == setOf(FirstQuestion.Days to 1, FirstQuestion.Cloud to null, FirstQuestion.Improve to null))
        expect(FirstQuestions().ask(title = 2, ended = false) == null)
        expect(FirstQuestions().ask(title = 2) == FirstQuestion.Days)
        expect(FirstQuestions().ask(title = 2) == null)

        asked.clear()
        val interrupted = FirstQuestions()
        available = false
        val before = attempts
        expect(interrupted.ask() == null && attempts == before + 1 && asked.isEmpty())
        available = true
        expect(interrupted.ask() == FirstQuestion.Days)
        expect(FirstQuestions().ask(signedIn = false, minor = true) == null)
        expect(FirstQuestions().ask(signedIn = false) == FirstQuestion.Improve)
        expect(FirstQuestions().ask() == FirstQuestion.Cloud)
        expect(FirstQuestions().ask() == null)
        val off = ImproveCard()
        expect(!off.usage && !off.diagnostics)
        val left = submit(off)
        expect(Purpose.entries.all { left.state(it) == Declined })
        val both = ImproveCard(usage = true, diagnostics = true)
        expect(both.answer(true) == null)
        val declined = submit(both, accept = false)
        expect(Purpose.entries.all { declined.state(it) == Declined })
        val diagnostic = submit(off.copy(diagnostics = true))
        expect(diagnostic.state(Usage) == Declined && diagnostic.state(Diagnostics) is Granted)
        val accepted = submit(both.copy(age = AgeAnswer.Adult))
        expect(Purpose.entries.all { accepted.state(it) is Granted })
        val minor = submit(both.copy(age = AgeAnswer.Under18))
        expect(minor.minor && Purpose.entries.all { minor.state(it) == Declined })
        staleAnswers()
        interruptedSelection()
        retireWithConsent()
        interruptedRecordOnce()
        interruptedAnswer()
        println("FirstQuestionsTest passed $checks checks")
    }
}

private fun AppConsentStore.record(answer: ImproveAnswer) {
    when (answer) {
        ImproveAnswer.Minor -> answerMinor()
        is ImproveAnswer.Choices -> recordChoices(answer.usage, answer.diagnostics, answer.adult)
    }
}
