@file:UseSerializers(
    AppIdSerializer::class,
    AssetIdSerializer::class,
    ClockSerializer::class,
    PinSerializer::class,
    ThreadIdSerializer::class,
)

package studio.script.model.ir

import kotlinx.serialization.EncodeDefault
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.UseSerializers
import studio.kernel.AppId
import studio.kernel.AssetId
import studio.kernel.PinId
import studio.kernel.StoryClock
import studio.kernel.ThreadId
import studio.script.model.AppIdSerializer
import studio.script.model.AssetIdSerializer
import studio.script.model.FrozenListSerializer
import studio.script.model.ThreadIdSerializer
import studio.script.model.frozenList

@Serializable
public sealed interface Target {
    /**
     * A number of a declared thing. Inside an [option] it is made from the thing itself, so an update cannot move it.
     * Without one it counts through all options, as Book 1 did.
     */
    @Serializable
    @SerialName("pick")
    @OptIn(ExperimentalSerializationApi::class, ExperimentalVersionOverloading::class)
    public data class Pick(
        val index: Int,
        @EncodeDefault(EncodeDefault.Mode.NEVER)
        @IntroducedAt("1.1")
        val option: Int? = null,
    ) : Target

    @Serializable
    @SerialName("message")
    @OptIn(ExperimentalSerializationApi::class, ExperimentalVersionOverloading::class)
    public data class Message(
        val thread: ThreadId,
        val fragment: String,
        /** The row he took it from. Two bubbles can read alike, so every piece he hands in names its own. No script does. */
        @EncodeDefault(EncodeDefault.Mode.NEVER)
        @IntroducedAt("1.1")
        val row: Int? = null,
    ) : Target

    @Serializable
    @SerialName("pin")
    public data class Pin(
        val id: PinId,
    ) : Target

    @Serializable
    @SerialName("hotspot")
    public data class Hotspot(
        val asset: AssetId,
        val region: String,
    ) : Target

    @Serializable
    @SerialName("time")
    public data class Time(
        val from: StoryClock,
        val to: StoryClock,
    ) : Target

    @Serializable
    @SerialName("file")
    public data class File(
        val id: AssetId,
    ) : Target

    /** One-based line across all pages. The file ID is the directory entry, not the document block ID. */
    @Serializable
    @SerialName("line")
    public data class Line(
        val file: AssetId,
        val number: Int,
    ) : Target

    @Serializable
    @SerialName("thread")
    public data class Thread(
        val id: ThreadId,
    ) : Target

    @Serializable
    @SerialName("app")
    public data class App(
        val id: AppId,
    ) : Target

    @Serializable
    @SerialName("text")
    public data class Text(
        val folded: String,
    ) : Target

    @Serializable
    @SerialName("against")
    public data class Against(
        val claim: ClaimId,
        val target: Target,
    ) : Target

    @OptIn(ExperimentalSerializationApi::class)
    @Serializable
    @SerialName("sequence")
    @ConsistentCopyVisibility
    public data class Sequence private constructor(
        @Serializable(with = FrozenListSerializer::class)
        val items: List<Target>,
        @EncodeDefault(EncodeDefault.Mode.NEVER)
        val openTail: Boolean = false,
    ) : Target {
        public constructor(items: Collection<Target>) : this(items.frozenList(), false)

        public constructor(items: Collection<Target>, openTail: Boolean) : this(items.frozenList(), openTail)
    }
}
