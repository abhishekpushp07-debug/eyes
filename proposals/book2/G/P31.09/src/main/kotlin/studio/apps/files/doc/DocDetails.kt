package studio.apps.files.doc

import studio.script.model.ir.Document

/** Display order is fixed even when two documents omit different metadata. */
internal enum class DetailField {
    NAME,
    KIND,
    PAGES,
    CREATED,
    MODIFIED,
    AUTHOR,
    PAGE_SIZE,
    MARGINS,
    TYPEFACE,
    NUMBERING,
    SENDER,
    RECEIVED,
}

/** Null selects the whole panel. Field identity is independent of locale and row count. */
internal data class DetailTarget(
    val fileId: String,
    val field: DetailField? = null,
)

internal data class DetailColumns(
    val field: DetailField,
    val label: String,
    val left: String?,
    val right: String?,
)

/** The host shares one instance per live question attempt across its panels and rows on the UI thread. */
internal class DetailAttempt(private val submit: (DetailTarget) -> Boolean) {
    private var available = true

    internal fun action(target: DetailTarget, current: (DetailTarget) -> DetailAttempt?): (() -> Boolean)? {
        if (!available) return null
        var used = false
        return confirm@{
            if (used || !available) return@confirm false
            used = true
            available = false
            // A throw can follow a committed write. Reopen only on a known refusal or a stale offer.
            val accepted = current(target) === this && submit(target)
            available = !accepted
            accepted
        }
    }
}

/**
 * The viewer supplies localized display words. Document.totalPages includes stub pages.
 * Each present row is formatted once. Comparisons and reader announcements use the same values.
 */
internal class DocDetails(
    private val fileId: String,
    name: String,
    kind: String,
    pages: Int,
    metadata: Map<DetailField, String?>,
    blank: String,
    label: (DetailField) -> String,
) {
    constructor(
        document: Document,
        name: String,
        kind: String,
        blank: String,
        label: (DetailField) -> String,
    ) : this(
        document.id,
        name,
        kind,
        document.totalPages,
        with(document.meta) {
            mapOf(
                DetailField.CREATED to created,
                DetailField.MODIFIED to modified,
                DetailField.AUTHOR to author,
                DetailField.PAGE_SIZE to pageSize,
                DetailField.MARGINS to margins,
                DetailField.TYPEFACE to typeface,
                DetailField.NUMBERING to numbering,
                DetailField.SENDER to sender,
                DetailField.RECEIVED to received,
            )
        },
        blank,
        label,
    )

    private val byField: Map<DetailField, Pair<String, String>>

    init {
        require(fileId.isNotBlank() && name.isNotBlank() && kind.isNotBlank() && pages > 0)
        require(blank.isNotBlank())
        val values = metadata.toMutableMap()
        require(DetailField.NAME !in values && DetailField.KIND !in values && DetailField.PAGES !in values)
        values[DetailField.NAME] = name
        values[DetailField.KIND] = kind
        values[DetailField.PAGES] = pages.toString()
        byField =
            buildMap {
                for (field in DetailField.entries) {
                    val value = values[field] ?: continue
                    val heading = label(field)
                    require(heading.isNotBlank())
                    put(field, heading to value.ifBlank { blank })
                }
            }
    }

    val rows: List<Pair<String, String>> = buildList { addAll(byField.values) }
    val lineTargets: List<DetailTarget> = buildList { byField.keys.forEach { add(DetailTarget(fileId, it)) } }

    private fun target(field: DetailField?): DetailTarget? =
        if (field == null || field in byField) DetailTarget(fileId, field) else null

    fun offer(active: Set<DetailTarget>, field: DetailField? = null): DetailTarget? =
        target(field)?.takeIf { it in active }

    /** The host resolves only this exact target while it is listed and its panel is open. */
    fun answer(field: DetailField? = null, current: (DetailTarget) -> DetailAttempt?): (() -> Boolean)? {
        val target = target(field) ?: return null
        return current(target)?.action(target, current)
    }

    /** Missing cells stay null. A blank-valued cell retains the same word as its panel. */
    fun compare(other: DocDetails): List<DetailColumns> =
        buildList {
            for (field in DetailField.entries) {
                val left = byField[field]
                val right = other.byField[field]
                val heading = left?.first ?: right?.first ?: continue
                add(DetailColumns(field, heading, left?.second, right?.second))
            }
        }
}
