package studio.script.compiler.sem

import studio.kernel.StoryClock
import studio.script.model.TitleManifest

public data class EventDef(
    val kind: String,
    val fields: Map<String, String>,
    val clock: StoryClock?,
)

public class EventGrammar(
    title: TitleManifest,
) {
    private val time = Regex("""(\d{1,2}:\d{2}) · (.*)""")
    private val rules =
        buildList {
            title.cardSeries.forEach { add(EventRule(EventKinds.CARD, it.pattern, it.id.value)) }
            title.eventPatterns.forEach { add(EventRule(it.kind, it.pattern)) }
            addAll(defaultRules(title))
        }

    public fun classify(text: String): EventDef {
        val prefix = time.matchEntire(text)
        val clock = prefix?.destructured?.component1()?.let { StoryClock.parse(it).getOrNull() }
        val body = prefix?.groupValues?.last() ?: text
        // Copied text brings other spaces. An event with one of them would be told as a line of the story.
        val event = listOf(body, body.plain()).distinct().firstNotNullOfOrNull { read(it, clock) }
        return event ?: EventDef(EventKinds.NARRATION, mapOf("text" to body), clock)
    }

    private fun read(
        body: String,
        clock: StoryClock?,
    ): EventDef? {
        for (rule in rules) rule.match(body, clock)?.let { return it }
        return null
    }
}

/** Whoever an event speaks of. A name of two words is the same name with any space between them. */
internal val roles = setOf("who", "who2", "actor", "target", "member", "members", "contact")

internal class EventRule(
    private val kind: String,
    pattern: String,
    private val series: String? = null,
) {
    private val regex = Regex(pattern)
    private val names = groupName.findAll(pattern).map { it.groupValues.last() }.toSet()

    fun match(
        body: String,
        clock: StoryClock?,
    ): EventDef? {
        val match = regex.matchEntire(body) ?: return null
        val fields =
            buildMap {
                for (name in names) {
                    match.groups[name]?.let {
                        put(
                            name,
                            if (name in
                                roles
                            ) {
                                it.value.plain()
                            } else {
                                it.value
                            },
                        )
                    }
                }
                if (series != null) put("series", series)
            }
        return EventDef(kind, fields, clock)
    }

    private companion object {
        val groupName = Regex("""\(\?<([A-Za-z][A-Za-z0-9]*)>""")
    }
}
