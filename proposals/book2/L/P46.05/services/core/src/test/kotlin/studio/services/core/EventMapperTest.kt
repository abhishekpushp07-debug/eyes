package studio.services.core

import studio.script.model.Skill
import studio.services.core.telemetry.*

object EventMapperTest {
    @JvmStatic
    fun main(args: Array<String>) {
        val questions = listOf(
            PackQuestion(87, Skill.Choose, listOf(7, 2)),
            PackQuestion(30, Skill.Proof, emptyList()),
            PackQuestion(20, Skill.Choose, listOf(55, 0, 3))
        )
        val answers = listOf(Answer(20, 8, 2, true, 15, 0), Answer(87, 0, 0, false, 2, 7))
        val mini = EpisodeRecord(TitleId.SampleA, 1, questions, answers, setOf(Comfort.Captions), 900)
        val settings = DailySample()
        var draws = 0
        var ids = 0L
        fun map(record: EpisodeRecord = mini, day: Int = 40, rate: Float = 1f) =
            EventMapper(settings, { draws += 1; 0.5f }, { BatchId(0, ++ids) })
                .map(record, day, rate, 12, 8, ReportLanguage.En)
        check(map(mini.copy(finishedSeconds = null)) == null && map(rate = 0f) == null)
        check(draws == 0 && ids == 0L)
        val batch = checkNotNull(map())
        check(batch.events == listOf(
            EpisodeBegan(TitleId.SampleA, 1),
            QuestionAnswered(TitleId.SampleA, 1, 3, Skill.Choose, 3, 2, true, 2),
            DecisionMade(TitleId.SampleA, 1, 3, 1),
            QuestionAnswered(TitleId.SampleA, 1, 1, Skill.Choose, 0, 0, false, 0),
            DecisionMade(TitleId.SampleA, 1, 1, 0),
            ComfortOn(TitleId.SampleA, 1, Comfort.Captions),
            EpisodeEnded(TitleId.SampleA, 1, 7)
        ))
        check(batch.events.filterIsInstance<QuestionAnswered>().size == answers.size)
        check(Batch::class.java.declaredFields.map { it.name }.toSet() ==
            setOf("id", "day", "appVersion", "titleVersion", "language", "events"))
        check(map(rate = 0.5f) == null && draws == 1 && ids == 1L)
        check(map(mini.copy(answers = listOf(answers.first().copy(decisionKey = -1)))) == null)
        check(map(mini.copy(questions = questions + questions.first())) == null)
        check(map(mini.copy(answers = answers + answers.first().copy(decisionKey = null))) == null)
        val invalid = listOf(
            mini.copy(episode = 0),
            mini.copy(questions = questions + questions.first()),
            mini.copy(answers = answers + answers.first()),
            mini.copy(answers = answers + Answer(30, 0, 0, false, 1, 4))
        )
        for (record in invalid) {
            check(map(record, day = 99) == null)
            check(settings.day == 40 && draws == 1 && ids == 1L) { "Bad episode advanced sampling to ${settings.day}" }
        }
        check(checkNotNull(map(day = 41)).id != batch.id && draws == 2 && ids == 2L)
        check(map(day = 40) == null)
        check(settings.day == 41 && settings.draw == 0.5f && draws == 2 && ids == 2L)
        check(map(day = 41, rate = 0.5f) == null && draws == 2 && ids == 2L)
        check(map(day = 42) != null && draws == 3 && ids == 3L)
        val prior = settings.current
        val stop = InterruptedException()
        fun interrupted(draw: () -> Float) {
            val mapper = EventMapper(settings, draw) { throw stop }
            check(runCatching { mapper.map(mini, 43, 1f, 12, 8, ReportLanguage.En) }.exceptionOrNull() === stop)
        }
        interrupted { throw stop }
        check(settings.current === prior)
        interrupted { 0.75f }
        check(settings.current == DailySample.Snapshot(43, 0.75f))
        check(map(day = 43, rate = 0.7f) == null && draws == 3 && ids == 3L)
        check(map(day = 44, rate = 0.4f) == null && draws == 4 && ids == 3L)
        check(map(day = 44, rate = 0.6f) != null && draws == 4 && ids == 4L)
        println("EventMapperTest PASS 1 synthetic mini, 2 answers, 2 decisions, 7 events, rollback, " +
            "4 invalid future records, 2 interruptions, rejected draw reused")
    }
}
