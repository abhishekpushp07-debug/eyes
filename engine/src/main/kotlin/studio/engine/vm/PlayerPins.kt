package studio.engine.vm

import kotlinx.serialization.json.JsonPrimitive
import studio.engine.world.Item
import studio.engine.world.PlayerPin
import studio.engine.world.drop
import studio.engine.world.save
import studio.kernel.Fold
import studio.kernel.PinId
import studio.kernel.StoryClock
import studio.kernel.StoryDate
import studio.kernel.ThreadId
import studio.script.model.ir.Op
import studio.script.model.ir.Target

/** The delimiter is outside the story id alphabet, so a bookmark cannot impersonate a story pin. */
internal val PlayerPin.evidenceId: PinId get() = PinId("saved:${thread.value}:$seq:$episode")

internal fun playerEvidence(raw: String): PlayerPin? {
    if (!raw.startsWith("saved:")) return null
    val thread = ThreadId.of(raw.substringAfter(':').substringBefore(':')).getOrNull() ?: return null
    val seq = raw.substringBeforeLast(':').substringAfterLast(':').toIntOrNull() ?: return null
    val episode = raw.substringAfterLast(':').toIntOrNull() ?: return null
    return PlayerPin(thread, seq, episode).takeIf { it.evidenceId.value == raw }
}

internal fun Execution.save(input: Input.SavePin): String? {
    val items = world.threads[input.thread]?.items ?: return "Unknown thread"
    if (items.none { it.seq == input.seq }) return "Item does not exist"
    val pin = PlayerPin(input.thread, input.seq, world.episode.episode)
    val saved = world.inventory.save(pin)
    if (saved === world.inventory) {
        return if (pin in saved.playerPins) "Item is already saved" else "Player pin limit reached"
    }
    world = world.copy(inventory = saved)
    return null
}

internal fun Execution.drop(input: Input.DropPin): String? {
    val dropped = world.inventory.drop(PlayerPin(input.thread, input.seq, world.episode.episode))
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
    if (!holds(saved)) return null
    val item = world.threads[saved.thread]?.items?.firstOrNull { it.seq == saved.seq } as? Item.Bubble ?: return pin
    val held =
        world.inventory.pins.entries
            .firstOrNull { item.matchesSource(saved.thread, it.value.source) }
    if (held != null) return held.key
    // A player who found the source independently need not have accepted the story's manual offer.
    for ((pc, op) in pack.ops.withIndex()) {
        if (op !is Op.Grant) continue
        val source = (pack.direction["pin.$pc"]?.get("source") as? JsonPrimitive)?.content
        if (item.matchesSource(saved.thread, source)) return op.pin
    }
    return pin
}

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
