@file:UseSerializers(ThreadIdSerializer::class)

package studio.script.model

import kotlinx.serialization.Serializable
import kotlinx.serialization.UseSerializers
import studio.kernel.ThreadId

@Serializable
public data class RecordingDef(
    val thread: ThreadId,
    val place: String,
    val writtenDurationSec: Int? = null,
)
