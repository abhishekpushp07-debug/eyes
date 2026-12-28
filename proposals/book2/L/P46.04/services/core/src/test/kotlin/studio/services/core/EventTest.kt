package studio.services.core

import kotlin.random.Random
import studio.script.model.Skill
import studio.services.core.telemetry.*

object EventTest {
    private class ScratchEvent(val note: String)

    @JvmStatic
    fun main(args: Array<String>) {
        val keys = setOf("title", "episode", "kind", "lengthBucket", "ordinal", "skill", "missBucket",
            "hintSteps", "usedOptions", "timeBucket", "option", "setting")
        val names = setOf("began", "ended", "answered", "decision", "comfort", "true", "false") +
            TitleId.entries.map { it.name } + Skill.entries.map { it.name } + Comfort.entries.map { it.name }
        val allowed = setOf(Int::class.java, Boolean::class.java, TitleId::class.java, Skill::class.java,
            Comfort::class.java)
        fun closed(type: Class<*>) = type.declaredFields.all { it.type in allowed }
        check(!closed(ScratchEvent::class.java))
        val rng = Random(4604)
        val seen = mutableSetOf<Class<*>>()
        repeat(10_000) {
            val title = TitleId.entries.random(rng)
            val episode = rng.nextInt(1, 256)
            val ordinal = rng.nextInt(1, 4096)
            val event = when (rng.nextInt(5)) {
                0 -> EpisodeBegan(title, episode)
                1 -> EpisodeEnded(title, episode, rng.nextInt(8))
                2 -> QuestionAnswered(title, episode, ordinal, Skill.entries.random(rng), rng.nextInt(4),
                    rng.nextInt(16), rng.nextBoolean(), rng.nextInt(8))
                3 -> DecisionMade(title, episode, ordinal, rng.nextInt(0, 256))
                else -> ComfortOn(title, episode, Comfort.entries.random(rng))
            }
            if (seen.add(event.javaClass)) check(closed(event.javaClass))
            val json = EventJson.encode(event)
            check(EventJson.decode(json) == event)
            check(json.first() == '{' && json.last() == '}')
            for (pair in json.drop(1).dropLast(1).split(',')) {
                val key = pair.substringBefore(':')
                val value = pair.substringAfter(':')
                check(keys.any { key == "\"$it\"" })
                check(value in listOf("true", "false") || names.any { value == "\"$it\"" } ||
                    value.isNotEmpty() && value.all { it in '0'..'9' })
            }
        }
        check(seen.size == 5)
        val zero = DecisionMade(TitleId.SampleA, 1, 1, 0)
        check(EventJson.decode(EventJson.encode(zero)) == zero)
        check(runCatching { zero.copy(option = -1) }.isFailure)
        val valid = EventJson.encode(EpisodeBegan(TitleId.SampleA, 1))
        listOf(valid.replace("SampleA", "other"), valid.replace("1", "0"), valid.replace("1", "99999999999"),
            valid.replace("1", "\"1\""), valid.replace("{", "{\"extra\":1,"),
            valid.replace("{", "{\"episode\":1,"), "", "{", valid + " ").forEach {
            check(EventJson.decode(it) == null)
        }
        println("EventTest PASS 5 kinds, 10000 round trips and token scans, 1 scratch field rejected, 9 invalid")
    }
}
