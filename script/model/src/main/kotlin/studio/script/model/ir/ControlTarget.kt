package studio.script.model.ir

import kotlinx.serialization.EncodeDefault
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** What a hand does to a phone. Each app kind adds its own. */
@Serializable
public enum class Control {
    RecorderStop,
}

@OptIn(ExperimentalSerializationApi::class)
@Serializable
@SerialName("control")
public data class ControlTarget(
    val control: Control,
    @EncodeDefault(EncodeDefault.Mode.NEVER)
    val on: Target? = null,
) : Target
