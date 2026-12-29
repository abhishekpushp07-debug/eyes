package studio.script.model.story

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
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
    val from: Int,
    val until: Int,
    val kept: Boolean = false,
    val video: VideoCall? = null,
) {
    public companion object {
        public const val ENDED: String = "call.ended"
        private val length = Regex("""(\d{1,4}) min (\d{1,4}) sec""")
        private const val MINUTE_SEC = 60

        /** Every connected call of an episode, in the order it was written. Coming back to the line opens no second one. */
        public fun of(
            cast: Cast,
            pack: EpisodePack,
        ): List<CallScript> {
            val lines = cast.threads.filter { it.kind == ThreadKind.CALL }.associateBy { it.id }
            var free = pack.ops.indices.first
            return pack.ops.mapIndexedNotNull { pc, op ->
                val context = (op as? Op.Enter)?.context as? OpContext.InThread
                val line = context?.let { lines[it.id] }.takeIf { pc >= free }
                line?.let { read(it, pack, pc) }?.also { free = it.until }
            }
        }

        private fun read(
            line: ThreadDef,
            pack: EpisodePack,
            from: Int,
        ): CallScript? {
            val with = line.members.singleOrNull() ?: return null
            val until = (from..pack.ops.lastIndex).firstOrNull { pack.ended(it) != null } ?: return null
            val seconds = pack.ended(until)?.let(::seconds)
            val fields = pack.direction["call.$from"]
            val kept = (fields?.get("kept") as? JsonPrimitive)?.booleanOrNull == true
            return CallScript(CallDef(line.id, with, seconds), from, until, kept, fields?.let(VideoCall::read))
        }

        private fun seconds(ended: SysEvent): Int? {
            val (minutes, seconds) = ended.fields["dur"]?.let(length::matchEntire)?.destructured ?: return null
            return minutes.toInt() * MINUTE_SEC + seconds.toInt()
        }

        private fun EpisodePack.ended(pc: Int): SysEvent? = (ops[pc] as? Op.Sys)?.event?.takeIf { it.kind == ENDED }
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
            (get(key) as? JsonPrimitive)?.content?.let { AssetId.of(it).getOrNull() }
    }
}
