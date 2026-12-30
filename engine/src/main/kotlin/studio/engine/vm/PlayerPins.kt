package studio.engine.vm

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonPrimitive
import studio.engine.world.EpisodeResult
import studio.engine.world.Item
import studio.engine.world.PlayerPin
import studio.engine.world.World
import studio.engine.world.drop
import studio.engine.world.grant
import studio.engine.world.save
import studio.kernel.AssetId
import studio.kernel.Fold
import studio.kernel.PinId
import studio.kernel.StoryClock
import studio.kernel.StoryDate
import studio.kernel.ThreadId
import studio.script.model.ir.Body
import studio.script.model.ir.Details
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Moment
import studio.script.model.ir.Op
import studio.script.model.ir.Phrase
import studio.script.model.ir.RegionAt
import studio.script.model.ir.Stretch
import studio.script.model.ir.Target
import studio.script.model.ir.asItStands
import studio.script.model.ir.pictureSource

/** The delimiter is outside the story id alphabet, so a bookmark cannot impersonate a story pin. */
internal val PlayerPin.evidenceId: PinId
    get() {
        val row = listOf(SAVED, thread.value, seq.toString(), episode.toString())
        return PinId((row + listOfNotNull(part?.address)).joinToString(":"))
    }

/** The address of a part is its own last field. It may hold the delimiter, so nothing can follow it. */
internal val Target.address: String get() = Json.encodeToString(Target.serializer(), this)

internal fun playerEvidence(raw: String): PlayerPin? {
    val fields = raw.split(':', limit = PART.inc())
    if (fields.first() != SAVED || fields.size < PART) return null
    val (thread, seq, episode) = fields.drop(SKIPPED)
    val row =
        PlayerPin(
            ThreadId.of(thread).getOrNull() ?: return null,
            seq.toIntOrNull() ?: return null,
            episode.toIntOrNull() ?: return null,
        )
    val pin = if (fields.size == PART) row else row.copy(part = addressed(fields.last()) ?: return null)
    return pin.takeIf { it.evidenceId.value == raw }
}

internal fun addressed(raw: String): Target? =
    try {
        Json.decodeFromString(Target.serializer(), raw)
    } catch (_: IllegalArgumentException) {
        null
    }

internal fun Execution.save(input: Input.SavePin): String? {
    val fault = if (input.episode == null) missing(input) else foreign(input.episode)
    if (fault != null) return fault
    val pin = PlayerPin(input.thread, input.seq, input.episode ?: world.episode.episode, input.part)
    val saved = world.inventory.save(pin)
    if (saved === world.inventory) {
        return if (pin in saved.playerPins) "Item is already saved" else "Player pin limit reached"
    }
    val known = input.evidence?.takeIf { input.episode != null }
    world = world.copy(inventory = if (known == null) saved else saved.grant(known, world.seq))
    return null
}

private fun Execution.missing(input: Input.SavePin): String? {
    val items = world.threads[input.thread]?.items ?: return "Unknown thread"
    return "Item does not exist".takeIf { items.none { it.seq == input.seq } }
}

private fun Execution.foreign(episode: Int): String? =
    "Not an earlier episode".takeIf { episode !in FIRST_EPISODE until world.episode.episode }

/**
 * Whether he marks what is not there. The machine knows no row of an earlier episode but the names of the chats. That the
 * player had such a row is for the session to prove. A row of today that is missing altogether is refused in [save].
 */
internal fun World.fault(input: Input.SavePin): String? {
    if (input.episode != null) return "Unknown thread".takeIf { cast.threads.none { it.id == input.thread } }
    val row = threads[input.thread]?.items?.firstOrNull { it.seq == input.seq } ?: return null
    return "The part is not in the item".takeIf { input.part?.let { row.yields(input.thread, it) } == false }
}

/** Whether [part] can have come out of this row. What feeds and papers hold is known only to the screen that shows them. */
internal fun Item.yields(
    thread: ThreadId,
    part: Target,
): Boolean =
    when (part) {
        is Target.Message -> thread == part.thread && this is Item.Bubble && part.fragment in searchableText()
        is Phrase -> yields(thread, part.of) && (part.of as? Target.Message)?.says(part.words) != false
        is Details -> yields(thread, part.of)
        else -> part.clip()?.let(::yields) != false
    }

private fun Target.clip(): AssetId? =
    when (this) {
        is Moment -> clip
        is Stretch -> clip
        is RegionAt -> clip
        else -> null
    }

private fun Target.Message.says(words: String): Boolean = words.asItStands() in fragment.asItStands()

/** A row that names its pictures and films gives a frame of those alone. */
private fun Item.yields(clip: AssetId): Boolean {
    val media = (this as? Item.Bubble)?.body as? Body.Media ?: return true
    return media.assets.isEmpty() || clip in media.assets
}

internal fun Execution.drop(input: Input.DropPin): String? {
    val dropped =
        world.inventory.drop(
            PlayerPin(input.thread, input.seq, input.episode ?: world.episode.episode, input.part),
        )
    if (dropped === world.inventory) return "Item is not saved"
    world = world.copy(inventory = dropped)
    return null
}

internal fun Execution.holdsMessage(input: Input.Submit): Boolean {
    val message = input.target as? Target.Message ?: return false
    val seq = input.seq ?: return false
    return holds(PlayerPin(message.thread, seq, input.episode ?: world.episode.episode))
}

private fun Execution.holds(pin: PlayerPin): Boolean =
    pin.episode == world.episode.episode && pin in world.inventory.playerPins

internal fun Execution.evidence(pin: PinId): PinId? {
    if (pin in world.inventory) return pin
    val saved = playerEvidence(pin.value) ?: return null
    return if (holds(saved)) storyPin(saved) ?: pin else null
}

private fun Execution.storyPin(saved: PlayerPin): PinId? {
    val item = world.threads[saved.thread]?.items?.firstOrNull { it.seq == saved.seq } as? Item.Bubble ?: return null
    val held =
        world.inventory.pins.entries
            .firstOrNull { item.isSource(saved, it.value.source) }
    // A player who found the source independently need not have accepted the story's manual offer.
    return held?.key ?: item.evidenceIn(pack.pinSources(), saved)
}

/** Where every pin of the episode comes from, as the writer typed it. */
internal fun EpisodePack.pinSources(): List<Pair<PinId, String>> =
    ops.withIndex().mapNotNull { (pc, op) ->
        val source = (direction["pin.$pc"]?.get("source") as? JsonPrimitive)?.content
        if (op is Op.Grant && source != null) op.pin to source else null
    }

internal fun Item.evidenceIn(
    sources: List<Pair<PinId, String>>,
    saved: PlayerPin,
): PinId? = (this as? Item.Bubble)?.let { row -> sources.firstOrNull { row.isSource(saved, it.second) }?.first }

/** A part never passes as the evidence of its whole row. But one picture of a clip can be evidence of its own. */
private fun Item.Bubble.isSource(
    saved: PlayerPin,
    source: String?,
): Boolean =
    when (val part = saved.part) {
        null -> matchesSource(saved.thread, source)
        is Moment -> source?.let(::pictureSource)?.matches(part) == true
        else -> false
    }

/**
 * What goes into the next episode. What he kept himself is the story's evidence there too, as it was all through this one:
 * the next pack cannot know any more where it stood. It is counted anew when he still takes or drops one after the last line.
 */
internal fun Execution.finish(): EpisodeResult {
    val own =
        world.inventory.playerPins
            .filter(::holds)
            .sortedBy { it.seq }
    val bag =
        own.fold(world.inventory) { bag, saved ->
            val pin = storyPin(saved)?.takeUnless { it in bag } ?: return@fold bag
            bag.grant(pin, saved.seq, null)
        }
    return world.copy(inventory = bag).finish()
}

private const val SAVED = "saved"
private const val SKIPPED = 1
private const val PART = 4
private const val FIRST_EPISODE = 1

private val messageSource = Regex("""message\(\s*([^,]+),\s*([^,]+),\s*"(.+)"\s*\)""")

internal fun sourceThread(source: String?): ThreadId? {
    val binding = messageSource.matchEntire(source ?: return null) ?: return null
    val (thread) = binding.destructured
    return ThreadId.of(thread.trim()).getOrNull()
}

internal fun Item.Bubble.matchesSource(
    thread: ThreadId,
    source: String?,
): Boolean {
    val binding = messageSource.matchEntire(source ?: return false) ?: return false
    val (name, whenSent, prefix) = binding.destructured
    if (thread.value != name.trim()) return false
    val sent = at ?: return false
    val clock = StoryClock.parse(whenSent.trim()).getOrNull()
    val matchesTime =
        if (clock ==
            null
        ) {
            sent.date == StoryDate.parse(whenSent.trim()).getOrNull()
        } else {
            sent.clock == clock
        }
    return matchesTime && Fold.normalize(searchableText()).startsWith(Fold.normalize(prefix))
}
