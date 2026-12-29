package studio.script.model.story

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.longOrNull
import studio.kernel.AssetId
import studio.script.model.CallDef
import studio.script.model.Cast
import studio.script.model.ThreadDef
import studio.script.model.ThreadKind
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.SysEvent

/**
 * A connected call as it stands in the pack: from the instruction that opens the line to the one that ends it.
 * Everything a picture needs hangs on [video]. Without it, or with the camera off, the same call is heard and read.
 */
public data class CallScript(
    val call: CallDef,
    val opensAt: Int,
    val endsAt: Int,
    val kept: Boolean = false,
    val video: VideoCall? = null,
) {
    public companion object {
        public const val ENDED: String = "call.ended"
        private val length = Regex("""(\d{1,4}) min (\d{1,4}) sec""")
        private const val MINUTE_SEC = 60

        /** Every connected call of an episode, in the order it was written. */
        public fun of(
            cast: Cast,
            pack: EpisodePack,
        ): List<CallScript> = CallReader(cast, pack).also { pack.ops.forEachIndexed(it::read) }.calls

        /** The length as the script writes it. */
        public fun seconds(ended: SysEvent): Int? {
            val (minutes, seconds) = ended.fields["dur"]?.let(length::matchEntire)?.destructured ?: return null
            return minutes.toInt() * MINUTE_SEC + seconds.toInt()
        }
    }
}

/**
 * A message in the middle does not begin a call again. Who calls back at once never left the line. The calls of an old
 * chat are over: it can be read in the middle of a call.
 */
private class CallReader(
    cast: Cast,
    private val pack: EpisodePack,
) {
    val calls = mutableListOf<CallScript>()
    private val lines = cast.threads.filter { it.kind == ThreadKind.CALL }.associateBy { it.id }
    private val oldChats =
        cast.threads
            .filter { it.kind == ThreadKind.ARCHIVE }
            .map {
                OpContext.InThread(
                    it.id,
                )
            }.toSet()
    private var inOldChat = false
    private var here: ThreadDef? = null
    private var open: IndexedValue<ThreadDef>? = null

    fun read(
        pc: Int,
        op: Op,
    ) {
        if (op is Op.Enter) {
            inOldChat = op.context in oldChats
            here = (op.context as? OpContext.InThread)?.let { lines[it.id] }
            here?.takeIf { it != open?.value }?.let { open = IndexedValue(pc, it) }
        }
        val event = if (inOldChat) null else (op as? Op.Sys)?.event ?: hangsUp(op)
        if (event?.kind in rings) open = here?.let { IndexedValue(pc.inc(), it) }
        if (event?.kind == CallScript.ENDED) end(pc, CallScript.seconds(event))
    }

    /** One answer may be the one that makes them hang up. */
    private fun hangsUp(op: Op): SysEvent? =
        (op as? Op.Ask)
            ?.let { pack.interactions.getOrNull(it.interaction) }
            ?.options
            .orEmpty()
            .flatMap { it.outcome }
            .firstNotNullOfOrNull { said -> (said as? Op.Sys)?.event?.takeIf { it.kind == CallScript.ENDED } }

    private fun end(
        pc: Int,
        seconds: Int?,
    ) {
        val (from, line) = open ?: return otherRoad(pc)
        open = null
        val with = line.members.singleOrNull() ?: return
        val fields = pack.direction["call.$from"]
        val kept = (fields?.get("kept") as? JsonPrimitive)?.booleanOrNull == true
        calls.add(CallScript(CallDef(line.id, with, seconds), from, pc, kept, fields?.let(VideoCall::read)))
    }

    /** Two roads of one call may each have their end. The call reaches to the last of them. */
    private fun otherRoad(pc: Int) {
        val last = calls.lastOrNull()?.takeIf { it.call.thread == here?.id } ?: return
        calls[calls.lastIndex] = last.copy(endsAt = pc)
    }

    private companion object {
        val rings = setOf("call.incoming", "call.dialing")
    }
}

/** [still] is the caller's picture: the first frame, and the whole call when the camera is off. */
public data class VideoCall(
    val still: AssetId,
    val pieces: List<Piece>,
) {
    /**
     * The clip that begins with the instruction [at]. A [loop] is the face that waits while the player thinks.
     * [lengthMs] is written by the compiler from the clip's frames; 0 when nobody knows it.
     */
    public data class Piece(
        val at: Int,
        val clip: AssetId,
        val loop: Boolean = false,
        val lengthMs: Long = UNKNOWN,
    )

    internal companion object {
        const val UNKNOWN = 0L

        fun read(fields: JsonObject): VideoCall? {
            val still = fields.asset("still") ?: return null
            val pieces = (fields["pieces"] as? JsonArray).orEmpty().mapNotNull { (it as? JsonObject)?.let(::piece) }
            return VideoCall(still, pieces)
        }

        private fun piece(fields: JsonObject): Piece? {
            val at = (fields["at"] as? JsonPrimitive)?.intOrNull
            val clip = fields.asset("clip")
            if (at == null || clip == null) return null
            val lengthMs = (fields["ms"] as? JsonPrimitive)?.longOrNull?.coerceAtLeast(UNKNOWN) ?: UNKNOWN
            return Piece(at, clip, (fields["loop"] as? JsonPrimitive)?.booleanOrNull == true, lengthMs)
        }

        private fun JsonObject.asset(key: String): AssetId? =
            (get(key) as? JsonPrimitive)?.contentOrNull?.let { AssetId.of(it).getOrNull() }
    }
}
