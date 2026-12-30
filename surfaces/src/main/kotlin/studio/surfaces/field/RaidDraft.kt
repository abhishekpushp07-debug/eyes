package studio.surfaces.field

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import kotlinx.collections.immutable.PersistentMap
import kotlinx.collections.immutable.toPersistentMap
import studio.engine.query.Field
import studio.script.model.scene.FloorPlan
import studio.script.model.scene.PlanPoint
import studio.script.model.story.FieldBrief
import studio.script.model.story.Order

/** Who goes where, until the order is given. A tap, a drag and a button all end in [post]. */
@Stable
internal class RaidDraft(
    val brief: FieldBrief.Raid,
    posts: Map<String, String> = emptyMap(),
    /** He comes back from a chat to the minute where he left them. */
    val clock: RunClock = RunClock(),
    override val voices: Voices = Voices(),
) : FieldPlay {
    /** The door of each unit that goes out. One that is missing stays behind. */
    var posts: PersistentMap<String, String> by mutableStateOf(posts.toPersistentMap())
        private set
    var picked: FieldBrief.Unit? by mutableStateOf(null)
        private set
    var asking: Boolean by mutableStateOf(false)
        private set
    override var given: Order? by mutableStateOf(null)
        private set
    override val order: Order
        get() = Order(brief.units.mapNotNull { unit -> posts[unit.id]?.let { Order.Move(it, unit.id) } })

    override val left: List<Any?> get() = listOf(picked?.id, asking, clock.minute, clock.fast) + voices.left
    override val runs: Boolean get() = given != null

    override fun goOn(left: List<Any?>) {
        pick(brief.units.find { it.id == left.firstOrNull() })
        if (left.getOrNull(QUESTION) == true) ask(open = true)
        if (given != null) {
            (left.getOrNull(MINUTE) as? Int)?.let(clock::next)
            if (left.getOrNull(HURRY) == true) clock.hurry()
            voices.goOn(left.drop(OWN))
        }
    }

    override fun over(run: Field.Run): Boolean = clock.over

    /** What happens is seen before anybody says it. */
    override suspend fun tell(
        run: Field.Run,
        speak: Speak,
        slow: Boolean,
    ) {
        if (slow) return voices.follow(run.calls(), speak)
        clock.run(run.end) { minute ->
            val calls = run.calls(minute)
            if (voices.said < calls.size) stay(BEAT)
            voices.say(calls, speak)
        }
    }

    /** One new thing at a time: the calls of this minute, and then the next minute in which something happens. */
    override fun next(run: Field.Run?) {
        val calls = run?.calls(clock.minute) ?: return
        val silent = voices.said >= calls.size
        voices.next(calls)
        if (silent) clock.next(run.moments.map { it.step.minute }.filter { it > clock.minute }.minOrNull())
    }

    /** Whoever takes a unit into his hand again has not decided yet. */
    fun pick(unit: FieldBrief.Unit?) {
        if (given != null) return
        picked = unit
        asking = false
    }

    /** Without a door the unit stays behind. A door out of its reach changes nothing. */
    fun post(
        unit: FieldBrief.Unit,
        door: String?,
    ) {
        val away = door != null && door !in unit.walk
        if (given != null || away) return
        posts = if (door == null) posts.removing(unit.id) else posts.putting(unit.id, door)
        picked = null
        asking = false
    }

    fun ask(open: Boolean) {
        asking = open && given == null
        picked = null
    }

    /** A resting finger has decided. Only where nobody is sent it is asked all the same: a plan not begun looks like that. */
    fun hold() {
        if (posts.isEmpty()) ask(open = true) else give()
    }

    /** To send nobody is an order too. */
    override fun give() {
        if (given != null) return
        given = order
        asking = false
        picked = null
    }
}

/** A title may mark where a unit waits, under the name of the unit. The others wait side by side at the lower edge. */
internal fun FloorPlan.start(
    brief: FieldBrief.Raid,
    unit: FieldBrief.Unit,
): PlanPoint =
    marks.firstOrNull { it.id == unit.id }?.at
        ?: PlanPoint(frame.width * (brief.units.indexOf(unit) + ONE) / (brief.units.size + ONE), frame.depth / EDGE)

/** The door the finger let go at. Doors that this unit cannot reach do not catch it. */
internal fun FloorPlan.caught(
    unit: FieldBrief.Unit,
    spot: Offset,
    map: PlanMap,
    within: Float,
): String? =
    unit.walk.keys
        .mapNotNull { door -> door(door)?.let { door to (map.of(it) - spot).getDistance() } }
        .filter { (_, far) -> far <= within }
        .minByOrNull { (_, far) -> far }
        ?.first

/** The places in what he left. */
private const val QUESTION = 1
private const val MINUTE = 2
private const val HURRY = 3
private const val OWN = 4
private const val EDGE = 10
private const val BEAT = 900L
private const val ONE = 1
