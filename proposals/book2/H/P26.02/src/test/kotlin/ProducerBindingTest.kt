import org.junit.Test

class ProducerBindingTest {
    private val owner = ProducerSwitch()
    private val row = LedgerEligibility.Row("item", "done")

    private fun verify(
        tasks: Map<String, List<String>>, module: String, vararg tests: String,
        required: Map<String, Set<String>> = emptyMap(),
    ): Boolean {
        val producers = tasks.map { (path, classes) ->
            ProducerSwitch.Producer(path, Any(), classes.map { reportId(it, "case:1") })
        }
        val run = owner.open(producers)
        for ((path, producer) in tasks.keys.zip(producers)) {
            check(run.beforeRead(producer.task, path))
            val leaves = producer.cases.map {
                check(run.result(producer.task, path, it, true))
                ProducerSwitch.Leaf(it, true)
            }
            check(run.drained(producer.task, path, ProducerSwitch.Outcome.FRESH, leaves))
        }

        val definition = LedgerEligibility.Definition(
            "item", setOf("JVM"), module = module, tests = tests.toList(), producers = required,
        )
        val inputs = ProducerSwitch.Inputs(listOf(listOf(definition)), listOf(row))
        var applied = false
        try {
            check(run.consume({ inputs }) { applied = true })
        } catch (e: IllegalArgumentException) {
            check(!applied && e.message.orEmpty().contains("item"))
        }
        check(!run.consume({ inputs }) { error("reused") })
        return applied
    }

    @Test fun sameClassFromAnotherModuleCannotSupplyMissingResult() {
        val tasks = mapOf(":a:test" to listOf("x.Other"), ":a:sub:test" to listOf("x.Check"))
        check(!verify(tasks, ":a", "x.Check"))
        check(!verify(tasks, ":a", "Other", "Check"))
        check(!verify(tasks, "b:sub", "Check"))
        check(verify(tasks, ":a:sub", "Check"))
    }

    @Test fun qualifyAmbiguousShortNames() {
        val tasks = mapOf(":a:test" to listOf("x.Check", "y.Check"))
        check(!verify(tasks, ":a", "Check"))
        check(verify(tasks, ":a", "x.Check", "y.Check"))
        check(!verify(tasks, ":a", "z.Check"))
    }

    @Test fun variantsMayRepeatAClassWithoutCreatingAmbiguity() {
        val tasks = mapOf(":a:debug" to listOf("x.Check"), ":a:release" to listOf("x.Check"))
        check(verify(tasks, ":a", "Check"))
        check(!verify(tasks, ":b", "Check"))
    }

    @Test fun repositoryChecksRequireAnUnambiguousProducer() {
        val tasks = mapOf(":a:test" to listOf("x.Check"), ":b:test" to listOf("x.Check"))
        check(!verify(tasks, "repo", "x.Check"))
        check(verify(tasks, ":b", "x.Check"))
    }

    private val both = mapOf("Check" to setOf(":a:debug", ":a:release"))
    private val debug = mapOf(":a:debug" to listOf("x.Check"))

    @Test fun debugAloneCannotProveBothVariants() {
        check(!verify(debug, ":a", "Check", required = both))
        check(verify(debug + (":a:release" to listOf("x.Check")), ":a", "Check", required = both))
    }

    @Test fun variantsCannotSubstituteAnUnrelatedPackage() {
        check(!verify(debug + (":a:release" to listOf("y.Check")), ":a", "Check", required = both))
    }

    @Test fun emptyOrMisspelledObligationsAreRejected() {
        check(!verify(debug, ":a", "Check", required = mapOf("Check" to emptySet())))
        check(!verify(debug, ":a", "Check", required = mapOf("Chekc" to setOf(":a:debug"))))
    }

    @Test fun plannedVariantsMustStillBelongToOneModule() {
        val tasks = debug + (":b:release" to listOf("x.Check"))
        val mixed = mapOf("Check" to tasks.keys)
        check(!verify(tasks, "repo", "Check", required = mixed))
        check(verify(tasks, "repo", "Check", required = mapOf("Check" to setOf(":a:debug"))))
        check(verify(debug + (":a:release" to listOf("x.Check")), "repo", "Check", required = both))
    }
}
