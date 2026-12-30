@file:UseSerializers(SavedPhoneId::class)

package studio.engine.director

import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.PersistentMap
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.persistentMapOf
import kotlinx.collections.immutable.toPersistentList
import kotlinx.serialization.EncodeDefault
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.UseSerializers
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import studio.engine.save.OmittedText
import studio.engine.save.SavedList
import studio.engine.save.SavedMap
import studio.engine.save.SavedPhoneId
import studio.engine.world.Ctx
import studio.kernel.PhoneId

/** The journal reconstructs story facts. Only presentation facts survive here. */
@Suppress("LongParameterList")
@OptIn(ExperimentalSerializationApi::class, ExperimentalVersionOverloading::class)
@Serializable
public data class DirectorSnapshot(
    val revealed: Int = 0,
    val focus: Ctx? = null,
    val locked: Boolean = true,
    val pace: Pace = Pace.NORMAL,
    @Serializable(with = SavedNotices::class)
    val notices: PersistentList<Notice> = persistentListOf(),
    @Serializable(with = SavedMap::class)
    val receipts: PersistentMap<Int, Receipt> = persistentMapOf(),
    val gate: Gate? = null,
    val elapsedHoldMs: Long = 0L,
    val completedEmits: Int = 0,
    @Serializable(with = OmittedText::class)
    val lockText: String? = null,
    val ending: EpisodeEnding? = null,
    val scene: SceneStarts? = null,
    val tension: Tension? = null,
    val ambient: Ambient? = null,
    val ended: Boolean = false,
    /** What a running clock had left, so that nobody gains or loses time by putting the phone away. */
    @IntroducedAt("1.4")
    @EncodeDefault(EncodeDefault.Mode.NEVER)
    val clocks: Clocks? = null,
) {
    /**
     * What the player had left when the phone was put away. Milliseconds of [TimePolicy.Extended], the finest of the three:
     * nothing is rounded, and the policy is a setting that may be another one when the save is opened.
     */
    @Suppress("LongParameterList")
    @OptIn(ExperimentalSerializationApi::class, ExperimentalVersionOverloading::class)
    @Serializable
    public data class Clocks(
        /** The question he has seen, by its interaction. One at 0 has run out and says so as soon as it is back. */
        val question: Int? = null,
        val questionMs: Long = 0,
        /** Shorter than the written time when a stretch ended sooner. */
        val questionTotalMs: Long = 0,
        /** The stretch in real time, by the story minutes of its beginning and its end. */
        val stretch: Long? = null,
        val stretchEnd: Long = 0,
        val stretchMs: Long = 0,
        /** 0: it goes at the player's pace and runs out for nobody. */
        val stretchTotalMs: Long = 0,
        /** The stretches that stand still on phones that lie elsewhere. */
        @IntroducedAt("1.4")
        @EncodeDefault(EncodeDefault.Mode.NEVER)
        @Serializable(with = SavedMap::class)
        val elsewhere: PersistentMap<PhoneId, Clocks> = persistentMapOf(),
    )
}

private object SavedNotices : KSerializer<PersistentList<Notice>> {
    private val delegate = SavedList(Notice.serializer())
    override val descriptor = delegate.descriptor

    override fun serialize(
        encoder: Encoder,
        value: PersistentList<Notice>,
    ) {
        // Older readers know SYSTEM. Replay recovers the burst kind from the saved sequence and part.
        val compatible =
            if (value.any { it.kind == NoticeKind.BURST }) {
                value
                    .map { if (it.kind == NoticeKind.BURST) it.copy(kind = NoticeKind.SYSTEM) else it }
                    .toPersistentList()
            } else {
                value
            }
        delegate.serialize(encoder, compatible)
    }

    override fun deserialize(decoder: Decoder): PersistentList<Notice> = delegate.deserialize(decoder)
}

internal fun DirectorState.snapshot(
    elapsedHoldMs: Long = 0L,
    completedEmits: Int = 0,
): DirectorSnapshot =
    DirectorSnapshot(
        revealed = revealed,
        focus = focus,
        locked = locked,
        pace = pace,
        notices = notices,
        receipts = receipts,
        gate = gate,
        elapsedHoldMs = elapsedHoldMs,
        completedEmits = completedEmits,
        lockText = lockText,
        ending = ending,
        scene = scene,
        tension = tension,
        ambient = ambient,
        ended = mode == DirectorMode.ENDED,
    )

/** Skippable waits, typing, and composition restart from the still-pending VM step. */
internal fun DirectorSnapshot.restore(): DirectorState =
    DirectorState(
        mode = if (ended) DirectorMode.ENDED else DirectorMode.IDLE,
        revealed = revealed,
        focus = focus,
        locked = locked,
        pace = pace,
        notices = notices,
        receipts = liveReceipts(),
        gate = gate,
        lockText = lockText,
        ending = ending,
        scene = scene,
        tension = tension,
        ambient = ambient,
    )

/** Older snapshots can contain receipts for seeded history. Clean both the public state and the timer input. */
private fun DirectorSnapshot.liveReceipts(): PersistentMap<Int, Receipt> {
    var live = receipts
    for (seq in receipts.keys) if (seq !in FIRST..revealed) live = live.removing(seq)
    return live
}

private const val FIRST = 1
