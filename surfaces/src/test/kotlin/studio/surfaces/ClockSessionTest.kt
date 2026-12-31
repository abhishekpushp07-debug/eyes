package studio.surfaces

import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import studio.engine.session.Intent
import studio.engine.vm.Input
import studio.kernel.PinId
import studio.kernel.StoryClock
import studio.kernel.ThreadId
import studio.script.model.ir.InfoTarget
import studio.script.model.ir.Target
import studio.surfaces.clock.ClockAnswers
import studio.surfaces.clock.ClockSource
import kotlin.test.Test

internal class ClockSessionTest {
    private val row = InfoTarget(GROUP, "a")
    private val interval = Target.Time(FROM, TO)
    private val rows = ClockAnswers(rows = true)
    private val intervals = ClockAnswers(intervals = true)

    @Test
    fun selectingADatedStatementUsesItsStableInfoTargetAndReplays() {
        // A clock that names its paper keeps its list back. Without one it would open it at once.
        val paper = ClockPolicy(binding = JsonObject(mapOf("artifact" to JsonPrimitive("info(${GROUP.value})"))))
        ClockFixture(row, policy = paper).use { run ->
            val clock = checkNotNull(run.open(run.info, rows))
            check(clock.statements.size == FOUR)
            check(clock.question?.options?.isEmpty() == true)
            check(!clock.row(-ONE) && !clock.row(FOUR))
            check(!clock.tap(clock.dots.first()))
            check(clock.row(ONE))
            run.assertOnly(Input.Submit(ZERO, row))
            check(clock.question == null && clock.statements.isEmpty() && !clock.row(ONE))
        }
    }

    @Test
    fun aHiddenOrForeignPageNeverManufacturesPointsOrAvailableAnswers() {
        ClockFixture(reveal = ONE.toLong()).use { run ->
            val hidden = checkNotNull(run.open(run.info, rows))
            check(hidden.groupPage() == null)
            check(hidden.statements.isEmpty() && hidden.dots.isEmpty() && !hidden.row(ZERO))
            val foreign = ClockSource.Info(ThreadId("foreign")) { error("Hidden contact") }
            val other = checkNotNull(run.open(foreign, rows))
            check(other.statements.isEmpty())
            val pins = ClockSource.Pins(listOf(PinId("unknown")), emptyList()) { error("Hidden evidence") }
            check(checkNotNull(run.open(pins, rows)).statements.isEmpty())
            check(
                run.inputs
                    .isEmpty(),
            )
        }
    }

    @Test
    fun unboundAndDeductionFormsUseOnlyPublishedOptions() {
        ClockFixture().use { run ->
            val unbound = checkNotNull(run.open())
            check(unbound.statements.isEmpty() && unbound.dots.isEmpty())
            check(unbound.question?.options?.size == THREE)
            val deduction = checkNotNull(run.open(run.info))
            check(deduction.groupPage()?.page?.thread == GROUP)
            check(deduction.statements.size == FOUR && deduction.question?.options?.size == THREE)
            check(!deduction.row(ZERO) && !deduction.intervals)
            check(!deduction.choose(THREE) && deduction.choose(TWO))
            run.assertOnly(Input.Choose(ZERO, TWO))
            check(deduction.groupPage() == null)
        }
    }

    @Test
    fun reverseTapsFromTheDisplayedLogSubmitAnOrderedClockPairOnce() {
        ClockFixture(interval).use { run ->
            val source = run.file(LOG)
            check(checkNotNull(run.open(source, intervals)).statements.isEmpty() && run.loads == ZERO)
            run.uncover()
            val clock = checkNotNull(run.open(source, intervals))
            check(run.loads == ONE && clock.dots.size == TWO)
            check(clock.statements.map { it.text } == listOf("Entry · West", "Entry · East"))
            val first = clock.dots.first()
            val last = clock.dots.last()
            check(!clock.tap(first.copy(statement = FOUR)))
            check(clock.tap(last) && clock.start == last)
            check(
                run.inputs
                    .isEmpty(),
            )
            check(clock.tap(first) && clock.start == null)
            run.assertOnly(Input.Submit(ZERO, interval))
            check(!clock.tap(first))
        }
    }

    @Test
    fun reverseDragRejectsAForeignEndpointAndReplaysTheActualRange() {
        ClockFixture(interval).use { run ->
            val clock = checkNotNull(run.open(run.info, intervals))
            val first = clock.dots.first()
            val last = clock.dots.single { it.at.clock == TO }
            check(!clock.drag(first, last.copy(at = last.at + DAY)))
            check(clock.drag(last, first))
            run.assertOnly(Input.Submit(ZERO, interval))
        }
    }

    @Test
    fun datesDoNotCollapseIntoAFalseSameDayAnswer() {
        ClockFixture(interval, last = DAY).use { run ->
            val clock = checkNotNull(run.open(run.info, intervals))
            check(!clock.intervals && clock.dots.isNotEmpty())
            check(!clock.drag(clock.dots.first(), clock.dots.last()))
            check(
                run.inputs
                    .isEmpty(),
            )
        }
    }

    @Test
    fun losingTheVisibleDirectoryBetweenTapsRevokesEveryAction() {
        ClockFixture(interval).use { run ->
            run.uncover()
            val clock = checkNotNull(run.open(run.file(LOG), intervals))
            val last = clock.dots.last()
            check(clock.tap(clock.dots.first()))
            run.revoke()
            check(clock.start == null && clock.dots.isEmpty() && clock.statements.isEmpty())
            check(!clock.tap(last) && clock.question == null)
            run.uncover()
            check(
                !clock.tap(last) &&
                    run.inputs
                        .isEmpty(),
            )
        }
    }

    /** The register of last evening still has its rows on the clock. */
    @Test
    fun aRegisterOfTheEveningBeforeIsAnsweredOnTheClock() {
        ClockFixture(interval, policy = ClockPolicy(evening = TWO)).use { run ->
            run.uncover()
            val clock = checkNotNull(run.open(run.file(LOG), intervals))
            check(clock.statements.map { it.text } == listOf("Entry · West", "Entry · East"))
            check(clock.tap(clock.dots.first()) && clock.tap(clock.dots.last()))
            run.assertOnly(Input.Submit(ZERO, interval))
        }
    }

    /** Hours write no night. The clock knows it from the order of the lines, and a stretch of a day or more has no name. */
    @Test
    fun aRegisterOfTwoNightsIsAnsweredOnTheNightThatWasMeant() {
        val (ten, eleven, midnight) =
            listOf(
                "22:00",
                "23:00",
                "00:00",
            ).map { checkNotNull(StoryClock.parse(it).getOrNull()) }
        val answer = Target.Time(eleven, midnight)
        val book = ClockPolicy(hours = listOf(ten, eleven, midnight, ten, eleven))
        ClockFixture(answer, policy = book).use { run ->
            run.uncover()
            val clock = checkNotNull(run.open(run.file(LOG), intervals))
            check(
                clock.intervals && clock.dots
                    .map { it.at.date }
                    .distinct()
                    .size == TWO,
            ) { "${clock.dots}" }
            check(!clock.drag(clock.dots.first(), clock.dots.last()) && run.inputs.isEmpty())
            check(clock.tap(clock.dots.first()) && clock.tap(clock.dots.last()) && run.inputs.isEmpty())
            check(clock.start == clock.dots.last()) { "Too far from the first one, so it is the first now" }
            check(clock.tap(clock.dots.last()) && clock.start == null)
            check(clock.tap(clock.dots[TWO]) && clock.tap(clock.dots[ONE]))
            run.assertOnly(Input.Submit(ZERO, answer))
        }
    }

    /** Also on the evening after the one on which he read it. */
    @Test
    fun documentTargetsRetainOriginalFileIdAndLineAcrossPageBreaks() {
        val line = Target.Line(DOCUMENT, THREE)
        for (evening in listOf(ONE, TWO)) {
            ClockFixture(line, policy = ClockPolicy(evening = evening)).use { run ->
                run.uncover()
                val clock = checkNotNull(run.open(run.file(DOCUMENT), rows)) { "Evening $evening" }
                check(clock.statements.last().text == "C" && clock.dots.isEmpty())
                check(clock.row(TWO))
                run.assertOnly(Input.Submit(ZERO, line))
            }
        }
    }

    @Test
    fun pausedAndRestartedActorsRejectOldTicketsEvenWithTheSameQuestion() {
        ClockFixture(row).use { run ->
            val clock = checkNotNull(run.open(run.info, rows))
            run.session.intent(Intent.Pause)
            check(clock.row(ONE))
            run.drain()
            check(run.results == listOf(false) && !clock.row(ONE))
            run.resume()
            run.session.intent(Intent.StartEpisode(ONE))
            run.resume()
            check(clock.statements.isEmpty() && !clock.row(ONE))
            val fresh = checkNotNull(run.open(run.info, rows))
            check(fresh.row(ONE))
            run.assertOnly(Input.Submit(ZERO, row))
            check(run.results == listOf(false, true))
        }
    }

    @Test
    fun restartBetweenMountAndLookupCannotReadTheEarlierInventory() {
        ClockFixture(interval).use { run ->
            run.uncover()
            val pending = run.prepare(run.file(LOG), intervals)
            run.session.intent(Intent.StartEpisode(ONE))
            run.resume()
            check(pending() == null && run.loads == ZERO)
        }
    }

    @Test
    fun tappingTheSameDotTwiceCancelsAndDraggingInPlaceCannotSubmit() {
        ClockFixture(interval).use { run ->
            val clock = checkNotNull(run.open(run.info, intervals))
            val dot = clock.dots.first()
            check(clock.tap(dot) && clock.tap(dot) && clock.start == null)
            check(!clock.drag(dot, dot))
            run.drain()
            check(
                run.inputs
                    .isEmpty() && run.results.isEmpty(),
            )
        }
    }

    @Test
    fun anotherToolCannotOpenTheClockOrReadItsFiles() {
        ClockFixture(tool = "search").use { run ->
            run.uncover()
            check(run.open(run.file(LOG), intervals) == null && run.loads == ZERO)
        }
    }
}
