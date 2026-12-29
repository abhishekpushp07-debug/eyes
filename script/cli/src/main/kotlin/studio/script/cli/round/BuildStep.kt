package studio.script.cli.round

import studio.script.cli.EpisodeFile
import studio.script.cli.TitleFolder
import studio.script.cli.nameThe
import studio.script.cli.refuse
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Op
import studio.script.model.pack.StructureHash
import studio.script.model.pack.TitlePack

/** What a new build makes of an episode that somebody may have opened already. */
internal enum class Change(
    val says: String,
) {
    NONE("unchanged"),
    WORDS("only words or pictures changed, everybody goes on where he was"),
    BUILT("built differently, whoever is in the middle of it goes on only if this build brings his edition along"),
    GONE("not in this build any more"),
}

/**
 * Two builds of one title side by side, each as it is handed out: cut after its last episode, because of a later one nobody
 * holds anything. [changes] has every episode of the earlier build by its slot, such as `s1/e02`.
 */
internal class BuildStep(
    earlier: TitleFolder,
    now: TitleFolder,
) {
    private val before = EpisodeFile.all(earlier)
    private val after = EpisodeFile.all(now)
    val changes: Map<String, Change>

    /** What stands in the way: something a save of the earlier build may hold, and this one does not know. */
    val findings: List<RoundFinding>

    init {
        if (earlier.pack.manifest.id != now.pack.manifest.id) refuse("The earlier build is another title")
        changes = before.associate { old -> old.slot to old.changedTo(after.find { it.slot == old.slot }) }
        val shown = before.flatMapTo(mutableSetOf()) { it.words }
        val gone = Kind.entries.associateWith { kind -> (kind.of(earlier.pack) - kind.of(now.pack)).filter(shown::nameThe) }
        findings =
            changes.filterValues { it == Change.GONE }.keys.map { RoundFinding(Clears.US, "$it is ${Change.GONE.says}") } +
            gone.flatMap { (kind, ids) -> ids.map { finding(kind.says, it) } } +
            before.groupBy { it.season }.flatMap { (season, old) ->
                val new = after.filter { it.season == season }
                val pins = old.flatMap { it.pack.grants() }.toSet() - new.flatMap { it.pins }.toSet()
                val flags = old.flatMap { it.pack.sets() }.toSet() - new.flatMap { it.pack.sets() + it.pack.reads() }.toSet()
                pins.map { finding("pin", it) } + flags.map { finding("flag", it) }
            }
    }

    /** One line for each episode. */
    fun lines(): List<String> = changes.map { (slot, change) -> "$slot: ${change.says}" }

    private fun finding(
        kind: String,
        id: String,
    ): RoundFinding {
        val place = before.first { setOf(id).any(it.words::nameThe) }.slot
        return RoundFinding(Clears.WRITER, "The $kind $id of $place is not in this build, and a player may hold it")
    }

    /** The names a title gives to what its episodes show. */
    private enum class Kind(
        val says: String,
        val of: (TitlePack) -> Set<String>,
    ) {
        PERSON("person", { title -> title.cast.contacts.mapTo(mutableSetOf()) { it.id.value } }),
        THREAD("conversation", { title -> title.cast.threads.mapTo(mutableSetOf()) { it.id.value } }),
        METER("meter", { title -> title.manifest.meters.mapTo(mutableSetOf()) { it.id.value } }),
        PICTURE("picture", { title -> title.assets.keys }),
    }
}

private fun EpisodeFile.changedTo(new: EpisodeFile?): Change =
    when {
        new == null -> Change.GONE
        pack.bare() == new.pack.bare() -> Change.NONE
        StructureHash.of(pack) == StructureHash.of(new.pack) -> Change.WORDS
        else -> Change.BUILT
    }

/** Without what only says how it was compiled. */
private fun EpisodePack.bare(): EpisodePack = copy(header = header.copy(contentHash = "", structureHash = "", release = false))

private fun EpisodePack.outcomes(): List<Op> = ops + interactions.flatMap { asked -> asked.options.flatMap { it.outcome } }

private fun EpisodePack.grants(): List<String> = outcomes().filterIsInstance<Op.Grant>().map { it.pin.value }

private fun EpisodePack.sets(): List<String> =
    interactions.flatMap { asked -> asked.options.flatMap { it.flags } }.map { it.value }

private fun EpisodePack.reads(): List<String> =
    outcomes().filterIsInstance<Op.JumpUnless>().flatMap { it.expr.flags }.map { it.value }
