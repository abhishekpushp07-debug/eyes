package studio.script.compiler.bind

import kotlinx.serialization.Serializable
import studio.kernel.AssetId
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Target
import studio.script.model.nearestKey
import studio.script.model.story.FieldBrief
import studio.script.model.story.FieldScene
import studio.script.model.story.FieldTruth
import studio.script.model.story.Order
import studio.script.model.story.RadioCall
import studio.script.model.story.Shows
import studio.script.model.story.StoryLine
import studio.script.model.story.StoryTable
import studio.script.model.story.Words
import studio.script.model.story.WriterOnly

/**
 * The scenes of an episode as the writer types them. What the player may know stands beside what is true, corner by
 * corner, so the two cannot fall apart. The compiler parts them before anything is packed.
 */
@Serializable
internal data class FieldSpecs(
    val field: List<FieldSpec> = emptyList(),
) {
    companion object {
        val TABLE: StoryTable<FieldSpecs> = StoryTable("field", serializer())
    }
}

/**
 * [at] is the question. One of the three blocks says what kind of scene it is. [purpose] is why the story has to go
 * outside here. It stays with the writer and is in no pack.
 */
@Serializable
internal data class FieldSpec(
    val at: StoryLine,
    @WriterOnly val purpose: String = "",
    val watch: WatchSpec? = null,
    val walk: WalkSpec? = null,
    val raid: RaidSpec? = null,
    val call: List<RadioCall> = emptyList(),
) {
    /** Null when the writer named no kind of scene, or several. */
    val scene: FieldScene?
        get() = listOfNotNull(watch?.scene(call), walk?.scene(call), raid?.scene(call)).singleOrNull()
}

@Serializable
@Suppress("LongParameterList") // One for each key of the block.
internal data class WatchSpec(
    @Words(false) val place: String,
    @Words(false)
    @Shows("clip")
    val clip: String,
    val fps: Int,
    val shots: Int,
    val sight: List<FieldBrief.Sight>,
    val window: List<FieldTruth.Window>,
) {
    fun scene(calls: List<RadioCall>): FieldScene {
        val brief = FieldBrief.Watch(AssetId(clip), shots, sight.sortedBy { it.frame }, fps, place)
        return FieldScene(brief, FieldTruth.Watch(window), calls)
    }
}

@Serializable
internal data class WalkSpec(
    @Words(false)
    @Shows("image")
    val plan: String,
    val sight: Int,
    val patience: Int,
    val corner: List<CornerSpec>,
) {
    fun scene(calls: List<RadioCall>): FieldScene {
        val brief = FieldBrief.Follow(plan, corner.map { FieldBrief.Corner(it.at, it.cue, it.ways) })
        val turns = corner.map { FieldTruth.Turn(it.right, it.crowded, it.eyes) }
        return FieldScene(brief, FieldTruth.Follow(turns, sight, patience), calls)
    }
}

/** The rows of a table are flat, so every key of a corner stands here. */
@Suppress("LongParameterList")
@Serializable
internal data class CornerSpec(
    @Words(false) val at: String,
    @Words val cue: String,
    @Words val ways: Map<String, String>,
    @Words(false) val right: String,
    val crowded: Boolean = false,
    @Words(false) val eyes: String? = null,
)

@Serializable
internal data class RaidSpec(
    @Words(false)
    @Shows("image")
    val plan: String,
    @Words val doors: Map<String, String>,
    val unit: List<FieldBrief.Unit>,
    val runner: List<FieldTruth.Runner>,
) {
    fun scene(calls: List<RadioCall>) = FieldScene(FieldBrief.Raid(plan, doors, unit), FieldTruth.Raid(runner), calls)
}

/** `order(gate: two, yard: one)`: where, and who or what. `order()` sends nobody and keeps nothing. */
internal object FieldTargets {
    fun order(call: TargetCall): Target? {
        if (call.arg.isEmpty()) return Order(emptyList()).target()
        val moves = call.parts.map { it.split(':').map(String::trim) }
        if (moves.any { it.size != MOVE || it.any(String::isEmpty) }) return null
        return Order(moves.map { (at, what) -> Order.Move(at, what) }).target()
    }

    fun written(order: Order): String = "order(${order.moves.joinToString { "${it.at}: ${it.what}" }})"

    private const val MOVE = 2
}

/** [path] is what is wrong, inside the row of the scene. */
internal class FieldFault(
    val path: String,
    val text: String,
)

/** What cannot be right however the player decides. */
internal fun FieldSpec.faults(): List<FieldFault> {
    val mute = call.indices.filter { call[it].line.isBlank() }
    return listOfNotNull(FieldFault("purpose", NO_PURPOSE).takeIf { purpose.isBlank() }) +
        watch?.faults().orEmpty() + walk?.faults().orEmpty() + raid?.faults().orEmpty() +
        mute.map { FieldFault("call[$it].line", "This call is only a sound. Write what is said.") }
}

private fun WatchSpec.faults(): List<FieldFault> {
    val few =
        listOfNotNull(
            wordless(place, "watch.place"),
            nameless(clip, "watch.clip"),
            atLeast(ONE, shots, "watch.shots", "The roll holds"),
            atLeast(ONE, fps, "watch.fps", "A second of the clip has"),
        ) +
            sight.mapIndexedNotNull { index, seen ->
                atLeast(FIRST, seen.frame, "watch.sight[$index].frame", "This is frame")
            } +
            window.mapIndexedNotNull { index, shown ->
                atLeast(FIRST, shown.from, "watch.window[$index].from", "This window begins at frame")
            }
    if (few.isNotEmpty()) return few
    val blank = sight.indices.filter { sight[it].line.isBlank() }
    val hidden = sight.indices.filter { index -> sight.take(index).any { it.frame == sight[index].frame } }
    return blank.map { FieldFault("watch.sight[$it].line", "This sight has no words. Write what can be seen.") } +
        hidden.map { FieldFault("watch.sight[$it].frame", "Frame ${sight[it].frame} has a sight already. $APART") } +
        window.indices.mapNotNull { index ->
            val shown = window[index]
            val open = shown.to - shown.from + ONE
            val least = fps * LONG_ENOUGH
            val best = { frame: Int -> window.filter { frame in it.from..it.to }.minOfOrNull { it.degree } }
            val text =
                when {
                    shown.to < shown.from -> "This window ends before it begins. Write from first and to last."
                    open < least -> "This window is open for $open frames. Give it four seconds, that is $least."
                    sight.none { it.frame in shown.from..shown.to && best(it.frame) == shown.degree } -> UNSEEN
                    else -> return@mapNotNull null
                }
            FieldFault("watch.window[$index]", text)
        }
}

private fun WalkSpec.faults(): List<FieldFault> =
    listOfNotNull(
        nameless(plan, "walk.plan"),
        atLeast(ONE, sight, "walk.sight", "Out of sight as often as this he is lost:"),
        atLeast(ONE, patience, "walk.patience", "Noticed as often as this he gives up:"),
    ) +
        corner.flatMapIndexed { index, corner ->
            val ways = corner.ways.keys
            listOfNotNull(
                FieldFault("walk.corner[$index].cue", NO_CUE).takeIf { corner.cue.isBlank() },
                FieldFault("walk.corner[$index].eyes", NO_EYES).takeIf { corner.eyes?.isBlank() == true },
                FieldFault(
                    "walk.corner[$index].right",
                    "This corner has no way '${corner.right}'. Write one of ${ways.joinToString()}.",
                ).takeIf { corner.right !in ways },
            ) + told(corner.ways, "walk.corner[$index].ways")
        }

private fun RaidSpec.faults(): List<FieldFault> {
    val shut = doors.keys.filter { door -> unit.none { door in it.walk } }

    fun known(
        path: String,
        door: String,
    ): FieldFault? {
        val text = "The plan has no door '$door'.${near(door, doors.keys)}"
        return FieldFault(path, text).takeIf { door !in doors }
    }
    return listOfNotNull(nameless(plan, "raid.plan")) +
        shut.map { FieldFault("raid.doors.$it", "No unit can reach this door. Give one its minutes.") } +
        told(doors, "raid.doors") +
        unit.flatMapIndexed { index, unit ->
            val path = "raid.unit[$index]"
            val twin = this.unit.take(index).any { it.sign.sounds(unit.sign) }
            val named = unit.id.isNotBlank() && this.unit.take(index).none { it.id.sounds(unit.id) }
            unit.walk.flatMap { (door, minutes) ->
                listOfNotNull(
                    known("$path.walk.$door", door),
                    atLeast(FIRST, minutes, "$path.walk.$door", "The way to $door takes"),
                )
            } +
                listOfNotNull(
                    FieldFault("$path.id", NO_ID).takeUnless { named },
                    wordless(unit.sign, "$path.sign"),
                    atLeast(ONE, unit.strength, "$path.strength", "A unit counts"),
                    FieldFault("$path.sign", "Two units answer to this name. Give each its own sign.").takeIf { twin },
                )
        } +
        runner.flatMapIndexed { index, runner ->
            val path = "raid.runner[$index]"
            runner.doors.mapNotNull { known("$path.doors", it) } +
                listOfNotNull(
                    FieldFault("$path.doors", NO_DOOR).takeIf { runner.doors.isEmpty() },
                    atLeast(FIRST, runner.minute, "$path.minute", "He leaves in minute"),
                    atLeast(ONE, runner.strength, "$path.strength", "To stop him takes"),
                )
        }
}

private fun atLeast(
    least: Int,
    value: Int,
    path: String,
    what: String,
): FieldFault? = FieldFault(path, "$what $value. Write $least or more.").takeIf { value < least }

private fun nameless(
    file: String,
    path: String,
): FieldFault? =
    FieldFault(path, "'$file' is no name of a file. Write small letters, digits and hyphens.").takeIf {
        AssetId.of(file).getOrNull() == null
    }

/** What he chooses from, by its name. Nobody could choose between two that read the same. */
private fun told(
    choices: Map<String, String>,
    path: String,
): List<FieldFault> =
    choices.entries.withIndex().mapNotNull { (index, choice) ->
        val (name, words) = choice
        val twin = choices.values.take(index).any { it.sounds(words) }
        wordless(words, "$path.$name") ?: FieldFault("$path.$name", TWIN).takeIf { twin }
    }

private fun String.sounds(other: String): Boolean = trim().equals(other.trim(), ignoreCase = true)

/** What he chooses from has to be there in words too, for the screen reader and the form in words. */
private fun wordless(
    words: String,
    path: String,
): FieldFault? =
    FieldFault(path, "Nothing would stand here. Write the words the player reads.").takeIf {
        words.isBlank()
    }

internal fun near(
    word: String,
    known: Collection<String>,
): String = nearestKey(word, known)?.let { " Did you mean '$it'?" }.orEmpty()

private const val FIRST = 0
private const val ONE = 1
private const val NO_PURPOSE = "Write what the story needs this scene for: purpose = \"...\". A chat would be shorter."
private const val APART = "Nobody would ever see this one. Give it a frame of its own."
private const val TWIN = "Another one here reads the same, so nobody could tell them apart. Write other words."
private const val NO_DOOR = "He tries no door, so nobody could stop him or see him go. Write the doors he runs to."
private const val NO_ID = "Orders and calls name a unit by its id. Give this one an id of its own."
private const val NO_EYES = "Nobody is named here. Write who notices him, or leave eyes out."
private const val NO_CUE = "The cue is empty, so the right way could only be guessed. Write what he can be seen to do."
private const val UNSEEN =
    "No sight tells of this window, so nobody can keep it who plays in words. Write a [[field.watch.sight]] in it."
private const val LONG_ENOUGH = 4

/** Whether anybody has bound it. A question whose options name nothing is a list of answers. */
internal fun InteractionDef.hasOrders(): Boolean = options.any { option -> option.targets.any { it !is Target.Pick } }
