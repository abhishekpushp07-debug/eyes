package studio.script.compiler.bind

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import studio.kernel.AssetId
import studio.kernel.ContactId
import studio.kernel.Problem
import studio.kernel.ProblemCode
import studio.script.compiler.lower.LoweredEpisode
import studio.script.compiler.lower.player
import studio.script.compiler.read.TitleSource
import studio.script.compiler.resolve.caller
import studio.script.compiler.resolve.withCalls
import studio.script.compiler.sem.EventKinds
import studio.script.model.ir.Op
import studio.script.model.story.CallReel
import studio.script.model.story.CallScript
import studio.script.model.story.VideoCall

private const val CALL = "call"
private const val STILL = "still"
private const val PIECE = "piece"
private const val CLIP = "clip"
private const val YES = "true"

/** What `[[call]]` says about a connected call: its picture, its short clips, or only that somebody kept it. */
internal fun LoweredEpisode.bindCalls(
    source: TitleSource,
    anchors: Anchors,
    problems: MutableList<Problem>,
): LoweredEpisode {
    val blocks =
        anchors.episode.bindings.overrides.file
            ?.blocks(CALL)
            .orEmpty()
    if (blocks.isEmpty()) return this
    val binding = VideoCallBinding(this, anchors, source, problems)
    blocks.forEach(binding::read)
    return copy(pack = pack.withTables(pack.tables, binding.calls))
}

/** Every file a binding file names, so that a missing one is told and the phone knows what there is. */
internal fun BindingFile.assets(): List<NamedAsset> =
    story?.assets().orEmpty() +
        blocks(CALL).flatMap { call ->
            val still = call[STILL]?.let { NamedAsset(it, "image", call.ref, CALL, NamedAsset.Use(alt = call["alt"])) }
            val clips =
                call.children(PIECE).mapNotNull { piece ->
                    piece[CLIP]?.let { NamedAsset(it, CLIP, call.ref, CALL) }
                }
            listOfNotNull(still) + clips
        }

private class VideoCallBinding(
    private val lowered: LoweredEpisode,
    private val anchors: Anchors,
    private val source: TitleSource,
    private val problems: MutableList<Problem>,
) {
    /** Beside the instruction that opens the line, where nothing of the story is told. */
    val calls = mutableMapOf<String, JsonObject>()
    private val ops = lowered.pack.ops
    private val cast = source.cast.withCalls(anchors.tree)
    private val scripts = CallScript.of(cast, lowered.pack)
    private val files by lazy { FilmFiles(source.titleDir) }

    fun read(block: BindingBlock) {
        val places = places(block) ?: return
        val call = callAt(places) ?: return refuse(block, "Point 'at' to the ring or to a line of an answered call")
        val key = "$CALL.${call.opensAt}"
        if (key in calls) return refuse(block, "This call has two blocks. Write everything into one")
        val still = block.asset(STILL)
        val pieces = block.children(PIECE).mapNotNull { piece(call, it) }
        calls[key] = fields(block, pieces)
        if (pieces.isEmpty() && STILL !in block.data) return
        if (still == null) return refuse(block, "Name the 'still' for everybody who does not see the film")
        check(block, call.copy(video = VideoCall(still, pieces.sortedBy { it.at })))
    }

    private fun check(
        block: BindingBlock,
        call: CallScript,
    ) {
        val pieces =
            call.video
                ?.pieces
                .orEmpty()
                .ifEmpty { return }
        val twice = pieces.groupBy { it.at }.values.firstOrNull { it.size > ONE }
        if (twice != null) return refuse(block, "One clip for one line: ${twice.joinToString { it.clip.value }}")
        val reel = CallReel(lowered.pack, call, source.player)
        val spoken = pieces.filterNot { it.loop }
        spoken.forEach { piece -> reel.fault(piece)?.let { refuse(block, it) } }
        val alone = (call.opensAt..call.endsAt).firstOrNull { reel.playersTurn(it) && !reel.isFaced(it) }
        if (alone != null) refuse(block, "No face waits at ${line(alone)}. Let a looping piece begin on the ring")
        val speakers = spoken.flatMap(reel::lines).map { (ops[it] as Op.Say).from }
        checkPeople(block, speakers + call.call.with)
    }

    private fun CallReel.fault(piece: VideoCall.Piece): String? {
        if (lines(piece).isEmpty()) return "Nobody speaks in '${piece.clip}'. Point it to a line of the caller"
        val lost = lost(piece).firstOrNull() ?: return null
        return "'${piece.clip}' ends where the story forks. Give ${line(lost)} a clip or a face of its own"
    }

    private fun checkPeople(
        block: BindingBlock,
        filmed: List<ContactId>,
    ) {
        for (who in filmed.toSet() - files.people) {
            val name = cast.contacts.first { it.id == who }.name
            refuse(block, "$name is on film without the owner's yes. The owner writes 'filmed = true' into cast.toml")
        }
    }

    private fun piece(
        call: CallScript,
        block: BindingBlock,
    ): VideoCall.Piece? {
        val clip = block.asset(CLIP)
        if (clip == null) {
            refuse(block, "Give each piece the name of its 'clip'")
            return null
        }
        val loop = block["loop"] == YES
        val places = places(block) ?: return null
        val inside = places.filter { it in call.opensAt..call.endsAt }
        // A face may wait from the first moment on, before anybody has said a word.
        val at =
            when {
                loop -> inside.firstOrNull() ?: call.opensAt.takeIf { callAt(places) == call }
                else -> inside.firstOrNull { ops[it] is Op.Say } ?: inside.firstOrNull()
            }
        if (at == null) {
            refuse(block, "'$clip' stands outside the call. Only a looping piece may stand on its ring")
            return null
        }
        return VideoCall.Piece(at, clip, loop, files.lengthMs(clip))
    }

    /** The writer points to a line of the call or to its ring, which stands in the chat before it. */
    private fun callAt(places: List<Int>): CallScript? =
        scripts.firstOrNull { call -> places.any { it in call.opensAt..call.endsAt } }
            ?: places.firstNotNullOfOrNull(::rungBy)

    private fun rungBy(pc: Int): CallScript? {
        val call = scripts.firstOrNull { it.opensAt > pc } ?: return null
        val rings = (pc until call.opensAt).mapNotNull { at -> ring(at)?.let { at to cast.caller(it) } }
        return call.takeIf { rings == listOf(pc to call.call.with) }
    }

    private fun ring(pc: Int): String? {
        val event = (ops[pc] as? Op.Sys)?.event?.takeIf { it.kind in rings } ?: return null
        return event.fields["who"].orEmpty()
    }

    private fun places(block: BindingBlock): List<Int>? {
        val found = anchors.at(block["at"].orEmpty(), block.ref)
        problems.addAll(found.problemsOrEmpty())
        val item = found.getOrNull() ?: return null
        return ops.indices.filter { lowered.sources.refs[it] == item.ref }
    }

    private fun BindingBlock.asset(key: String): AssetId? = get(key)?.let { AssetId.of(it).getOrNull() }

    private fun line(pc: Int) = "line ${lowered.sources.refs[pc].line}"

    private fun refuse(
        block: BindingBlock,
        message: String,
    ) {
        problems.add(invalid(block.ref, message, ProblemCode.BIND_CALL_INVALID))
    }

    private companion object {
        const val ONE = 1
        val rings = setOf(EventKinds.CALL_INCOMING, EventKinds.CALL_DIALING)
    }
}

private fun fields(
    block: BindingBlock,
    pieces: List<VideoCall.Piece>,
): JsonObject =
    JsonObject(
        buildMap<String, JsonElement> {
            block[STILL]?.let { put(STILL, JsonPrimitive(it)) }
            if (pieces.isNotEmpty()) put("pieces", JsonArray(pieces.sortedBy { it.at }.map(::fields)))
            if (block["kept"] == YES) put("kept", JsonPrimitive(true))
        },
    )

private fun fields(piece: VideoCall.Piece) =
    JsonObject(
        mapOf(
            "at" to JsonPrimitive(piece.at),
            CLIP to JsonPrimitive(piece.clip.value),
            "loop" to JsonPrimitive(piece.loop),
            "ms" to JsonPrimitive(piece.lengthMs),
        ),
    )
