package studio.services.core.telemetry

import studio.services.core.consent.ConsentState.Granted
import studio.services.core.consent.ConsentStore
import studio.services.core.consent.Purpose.Usage

data class ShareWindow(
    val title: TitleId,
    val titleVersion: Int,
    val episode: Int,
    val day: Int,
    val finished: Boolean,
    val titlePage: Boolean,
    val enabled: Boolean,
    val online: Boolean,
    val deletionPending: Boolean
)

// One instance on the app writer. The synchronous fixture port returns a compact P46.10 document or null.
class ChoiceShares(
    private val consent: ConsentStore,
    private val window: () -> ShareWindow,
    private val get: (String) -> String?
) {
    private var day = -1
    private val attempts = mutableMapOf<Pair<TitleId, Int>, Pair<Int, Map<Int, List<Int>>>>()

    fun percentage(own: DecisionMade): Int? {
        val page = window()
        if (page.title != own.title || page.episode != own.episode || page.titleVersion < 0 ||
            page.day < 0 || page.day < day || !page.finished || !page.titlePage || !page.enabled ||
            !page.online || page.deletionPending || consent.state(Usage) !is Granted) return null
        if (day != page.day) {
            day = page.day
            attempts.clear()
        }
        val key = page.title to page.episode
        if (key !in attempts) {
            attempts[key] = page.titleVersion to emptyMap()
            val raw = get("/shares/${page.title.name}/${page.titleVersion}/${page.episode}.json") ?: return null
            if (page != window() || consent.state(Usage) !is Granted) return null
            attempts[key] = page.titleVersion to (decode(page, raw) ?: return null)
        }
        val (version, shares) = attempts.getValue(key)
        if (version != page.titleVersion) return null
        return shares[own.ordinal]?.getOrNull(own.option)
    }

    // Accept exactly the ASCII spelling and increasing ordinal keys of JSON.stringify(choiceDocument(...)).
    private fun decode(page: ShareWindow, raw: String): Map<Int, List<Int>>? {
        val prefix = """{"title":"${page.title.name}","titleVersion":${page.titleVersion},"episode":${page.episode},"decisions":{"""
        if (raw.length > 32768 || !raw.startsWith(prefix) || !raw.endsWith("]}}")) return null
        fun number(s: String) = s.toIntOrNull()?.takeIf { it.toString() == s }
        val result = mutableMapOf<Int, List<Int>>()
        var previous = 0
        for (cell in raw.removePrefix(prefix).dropLast(3).split("],")) {
            if (!cell.startsWith('"')) return null
            val parts = cell.drop(1).split("""":[""")
            if (parts.size != 2) return null
            val ordinal = number(parts[0]) ?: return null
            if (ordinal <= previous || ordinal > 4095) return null
            previous = ordinal
            val values = parts[1].split(',')
            if (values.size > 256) return null
            result[ordinal] = values.map { s ->
                number(s)?.takeIf { it in 0..100 && it % 5 == 0 } ?: return null
            }
        }
        return result
    }
}
