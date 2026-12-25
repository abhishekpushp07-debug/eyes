import org.gradle.api.Project
import org.gradle.api.Task
import org.gradle.api.tasks.TaskProvider
import org.gradle.api.tasks.testing.Test
import org.gradle.kotlin.dsl.named
import org.gradle.kotlin.dsl.register
import org.gradle.kotlin.dsl.withType

internal const val CLOCK_TEST = "clockTest"

private val clockMethods =
    mapOf(
        ":script:compiler" to listOf("PackBudgetTest.everyEpisodeFitsBothBudgets"),
        ":engine" to
            listOf(
                "ReplayerTest.reproducesTwoHundredLiveJournalsAtTheReplayBudget",
                "ItemTest.appendsUseASharedPersistentTail",
                "TareekhFirstRightTest.firstRightSeasonFitsTheExecutionBudget",
                "HistoryTest.oneFreshEpisodeOfHistoryLoadsInUnderTenMilliseconds",
                "LoaderTest.aLateFirstEpisodeResumesUnderTheMedianBudget",
            ),
        ":sim" to listOf("CampaignBenchTest.fullCarriedSeasonFitsTheFourCoreBudget"),
        ":app" to listOf("SavedBootBudgetTest.verifiedMidpointBootFitsTheJvmBudget"),
        ":apps:evidence" to listOf("PickerFrameTest.measureSixtyPinsFromPreparedOwnerToFirstLayout"),
    )

// Gate runs separate wall-clock budgets. A developer running a single test can still select it normally.
internal fun clockTests(
    modules: List<Project>,
    verifying: Boolean,
): List<TaskProvider<Task>> {
    val clocks = mutableListOf<TaskProvider<Task>>()
    for (module in modules) {
        val methods = clockMethods[module.path] ?: continue
        val tests = module.tasks
        if (verifying) {
            tests.withType<Test>().configureEach {
                if (name != CLOCK_TEST) methods.forEach(filter::excludeTestsMatching)
            }
        }
        val base = tests.named<Test>(if ("testDebugUnitTest" in tests.names) "testDebugUnitTest" else "test")
        val previous = clocks.toList()
        tests.register<Test>(CLOCK_TEST) {
            group = "verification"
            testClassesDirs = base.get().testClassesDirs
            classpath = base.get().classpath
            methods.forEach(filter::includeTestsMatching)
            maxParallelForks = 1
            mustRunAfter(previous)
            doNotTrackState("Timing results belong to the current machine and run.")
        }
        clocks.add(tests.named(CLOCK_TEST))
    }
    return clocks
}
