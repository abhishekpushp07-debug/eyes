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
    private class Attempt(val version: Int, val grant: Granted) {
        var shares = emptyMap<Int, List<Int>>()
    }

    private var day = -1
    private val attempts = mutableMapOf<Pair<TitleId, Int>, Attempt>()

    // Observe rollover even on a blocked visit or a missing reply. Never reopen an older day.
    private fun observe() = window().also { page ->
        if (page.day > day) {
            day = page.day
            attempts.clear()
        }
    }

    fun percentage(own: DecisionMade): Int? {
        val page = observe()
        if (page.title != own.title || page.episode != own.episode || page.titleVersion < 0 ||
            page.day < 0 || page.day != day || !page.finished || !page.titlePage || !page.enabled ||
            !page.online || page.deletionPending) return null
        val grant = consent.state(Usage) as? Granted ?: return null
        val key = page.title to page.episode
        val cached = attempts[key]
        val attempt = cached ?: Attempt(page.titleVersion, grant)
        if (attempt.version != page.titleVersion || attempt.grant !== grant) return null
        if (cached == null) {
            attempts[key] = attempt
            val raw = get("/shares/${page.title.name}/${page.titleVersion}/${page.episode}.json")
            if (observe() != page || raw == null || consent.state(Usage) !== grant ||
                attempts[key] !== attempt) return null
            attempt.shares = decode(page, raw) ?: return null
        }
        return attempt.shares[own.ordinal]?.getOrNull(own.option)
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
