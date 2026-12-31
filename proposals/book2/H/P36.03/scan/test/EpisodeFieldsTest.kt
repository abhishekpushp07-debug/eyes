package studio.script.compiler.report

import org.junit.Test

class EpisodeFieldsTest {
    private val name = "s1/e01.pack"
    private val files = mapOf(name to byteArrayOf(1), "title.pack" to byteArrayOf(2))
    private val header = mapOf(
        "title" to "demo", "season" to "s1", "episode" to 1,
        "name" to "one", "date" to "29 Feb 2024", "logline" to "",
    )
    private val fields = mapOf("date" to "29 Feb 2024")
    private val event = mapOf("kind" to "day", "fields" to fields)
    private val sys = mapOf("type" to "sys", "event" to event)
    private val ask = mapOf("type" to "ask", "interaction" to 1)
    private val items = listOf(mapOf("tool" to null), mapOf("tool" to "clock"))
    private val choice = mapOf("choice.1" to mapOf("tool" to "clock"))
    private val evidence = EpisodeEvidence(
        listOf(null, "clock"), mapOf(0 to ("day" to fields)), mapOf(1 to (1 to "clock")),
    )

    private fun clean(
        interactions: List<*> = items,
        ops: List<*> = listOf(sys, ask),
        direction: Map<String, *> = choice,
        proof: EpisodeEvidence = evidence,
    ): Boolean {
        val root = mapOf("header" to header, "ops" to ops, "interactions" to interactions, "direction" to direction)
        val before = root.toString()
        val errors = AssetsLedger.scanPackFields(files, setOf(name), evidence = mapOf(name to proof)) { key, _ ->
            if (key == name) root else mapOf("id" to "demo")
        }
        check(before == root.toString())
        return errors.isEmpty()
    }

    @Test fun matchNullableToolsAndExactEvent() {
        check(clean())
        check(!clean(items.reversed()))
        check(!clean(listOf(emptyMap<String, String>(), items.last())))
        check(!clean(ops = listOf(sys + ("type" to "say"), ask)))
        check(!clean(proof = evidence.copy(events = mapOf(0 to ("other" to fields)))))
        check(!clean(proof = evidence.copy(events = emptyMap())))
    }

    @Test fun requireBoundAskAtItsOriginalIndex() {
        check(!clean(ops = listOf(sys, ask + ("interaction" to 0))))
        check(!clean(ops = listOf(sys, ask + ("type" to "page"))))
        check(!clean(direction = mapOf("choice.1" to mapOf("tool" to "other"))))
        check(!clean(direction = choice + ("choice.01" to choice.values.first())))
    }

    @Test fun retainEverySiblingForPrivateFieldChecks() {
        val hidden = listOf(mapOf("tool" to "clock"))
        check(!clean(listOf(items.first() + ("x" to hidden), items.last())))
        check(!clean(ops = listOf(sys + ("event" to event + ("x" to hidden)), ask)))
        check(!clean(direction = mapOf("choice.1" to choice.values.first() + ("x" to hidden))))
    }
}
