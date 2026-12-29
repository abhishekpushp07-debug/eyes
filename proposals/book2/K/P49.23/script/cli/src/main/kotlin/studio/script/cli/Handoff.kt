package studio.script.cli

import java.util.concurrent.CancellationException

/** In-memory index only. Each enrollment pins one occurrence through the last current check. */
internal class Handoff(private val enroll: (Audience) -> Inputs?) {
    enum class Audience { WRITER, BUILDER }
    enum class Kind(val audience: Audience) {
        WRITING(Audience.WRITER),
        ART(Audience.WRITER),
        VOICE_AND_SOUND(Audience.WRITER),
        TRANSLATION(Audience.WRITER),
        MODELS(Audience.WRITER),
        STORE_TEXTS(Audience.WRITER),
        PACE(Audience.WRITER),
        STORYBOARDS(Audience.WRITER),
        CHANGED_SCRIPTS(Audience.BUILDER),
        ANSWERS(Audience.BUILDER),
        DIFF(Audience.BUILDER),
    }

    class Revision
    class Ids(val revision: Revision, val kind: Kind, val values: List<String>)
    class Diff(val revision: Revision, val tag: String, val seasonBreak: Boolean)

    interface Inputs {
        val revision: Revision
        fun expected(kind: Kind): Ids?
        fun listed(kind: Kind): Ids?
        fun paperWriting(): Ids?
        fun paperScans(): Ids?
        fun diff(): Diff?
        fun current(): Boolean
    }

    class Index(val audience: Audience, val lists: Map<Kind, List<String>>, val seasonBreak: Boolean?) {
        val counts = buildMap { for ((kind, ids) in lists) put(kind, ids.size) }
    }

    fun index(args: List<String>): Index? {
        val audience = when (args) {
            listOf("--to", "writer") -> Audience.WRITER
            listOf("--to", "builder") -> Audience.BUILDER
            else -> return null
        }
        return try {
            val input = enroll(audience) ?: return null
            val revision = input.revision

            fun checked(batch: Ids?, kind: Kind): Set<String> {
                require(batch != null && batch.revision === revision && batch.kind == kind)
                val ids = mutableSetOf<String>()
                for (id in batch.values) require(token.matches(id) && ids.add(id))
                return ids
            }

            val lists = buildMap {
                for (kind in Kind.entries) {
                    if (kind.audience != audience) continue
                    val expected = checked(input.expected(kind), kind)
                    val rows = checked(input.listed(kind), kind)
                    require(rows == expected)
                    put(kind, buildList { addAll(rows.sorted()) })
                }
            }
            val seasonBreak = when (audience) {
                Audience.WRITER -> {
                    require(lists.getValue(Kind.WRITING).containsAll(checked(input.paperWriting(), Kind.WRITING)))
                    require(lists.getValue(Kind.ART).containsAll(checked(input.paperScans(), Kind.ART)))
                    val episodes = lists.getValue(Kind.PACE)
                    require(episodes.isNotEmpty() && episodes == lists.getValue(Kind.STORYBOARDS))
                    null
                }
                Audience.BUILDER -> {
                    val diff = input.diff() ?: return null
                    require(diff.revision === revision && lists.getValue(Kind.DIFF) == listOf(diff.tag))
                    diff.seasonBreak
                }
            }
            val index = Index(audience, lists, seasonBreak)
            index.takeIf { input.current() && input.revision === revision }
        } catch (interrupted: InterruptedException) {
            Thread.currentThread().interrupt()
            throw interrupted
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            null
        }
    }

    // Opaque synthetic IDs only. Never interpret an ID as a path.
    private val token = Regex("[a-z0-9][a-z0-9-]{0,47}")
}
