@file:OptIn(ExperimentalSerializationApi::class)
@file:UseSerializers(ContactIdSerializer::class, InstantSerializer::class, PlaceSerializer::class)

package studio.script.model.story

import kotlinx.serialization.EncodeDefault
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.Serializable
import kotlinx.serialization.UseSerializers
import studio.kernel.ContactId
import studio.kernel.PlaceId
import studio.kernel.StoryInstant
import studio.script.model.ContactIdSerializer
import studio.script.model.FrozenListSerializer
import studio.script.model.ir.InstantSerializer
import studio.script.model.ir.PlaceSerializer
import studio.script.model.ir.Target

/** What the writer says things prove about a time, resolved for one episode. */
@Serializable
public data class TimelineTable(
    @Serializable(with = FrozenListSerializer::class)
    val lanes: List<Lane>,
    @Serializable(with = FrozenListSerializer::class)
    val facts: List<Fact>,
    @EncodeDefault(EncodeDefault.Mode.NEVER)
    @Serializable(with = FrozenListSerializer::class)
    val clocks: List<Clock> = emptyList(),
    @EncodeDefault(EncodeDefault.Mode.NEVER)
    @Serializable(with = FrozenListSerializer::class)
    val ways: List<Way> = emptyList(),
    /** A shorter silence is no more than people being quiet. */
    @EncodeDefault(EncodeDefault.Mode.NEVER)
    val shortest: Int = SHORTEST,
) {
    init {
        require(sound) { "The table does not hold together" }
    }

    /** A person of the cast, or a thing with a [name] of its own. */
    @Serializable
    public data class Lane(
        val id: LaneId,
        @EncodeDefault(EncodeDefault.Mode.NEVER)
        val contact: ContactId? = null,
        @EncodeDefault(EncodeDefault.Mode.NEVER)
        val name: String? = null,
    )

    /** [at] is the time the source shows, give or take [about] minutes; [clock] names the clock that printed it. */
    @Serializable
    @Suppress("LongParameterList")
    public data class Fact(
        val source: Target,
        val lane: LaneId,
        val at: StoryInstant,
        @EncodeDefault(EncodeDefault.Mode.NEVER)
        val lasts: Int = NONE,
        @EncodeDefault(EncodeDefault.Mode.NEVER)
        val place: PlaceId? = null,
        @EncodeDefault(EncodeDefault.Mode.NEVER)
        val clock: String? = null,
        @EncodeDefault(EncodeDefault.Mode.NEVER)
        val about: Int = NONE,
    ) {
        public fun laid(offset: Int): LaneFact = LaneFact(source, lane, at, lasts, place, offset, about)
    }

    /** A clock that is wrong by a known amount: minus seven when it runs seven minutes fast. */
    @Serializable
    public data class Clock(
        val id: String,
        val name: String,
        val offset: Int,
        /** Where the player reads of the error. Absent when he knows it from an earlier episode. */
        @EncodeDefault(EncodeDefault.Mode.NEVER)
        val told: Target? = null,
    )

    private val sound: Boolean
        get() {
            val names = lanes.map { it.id }
            val dials = clocks.map { it.id }
            return names.distinct() == names && dials.distinct() == dials && measured && shortest > NONE &&
                lanes.all { (it.contact == null) != (it.name == null) } &&
                facts.all {
                    it.lane in names && it.lasts >= NONE && it.about >= NONE &&
                        (it.clock == null || it.clock in dials)
                }
        }

    /** Every road leads somewhere, and nobody says two things about one road. */
    private val measured: Boolean
        get() {
            val roads = ways.map { setOf(it.from, it.to) }
            return roads.distinct() == roads && ways.all { it.minutes >= NONE && it.from != it.to }
        }

    public companion object {
        private const val SHORTEST = 5
        private const val NONE = 0
        public val TABLE: StoryTable<TimelineTable> = StoryTable("timeline", serializer(), picture = true)
    }
}
