package studio.script.model.ir

import kotlinx.serialization.EncodeDefault
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import studio.script.model.FrozenSetSerializer

/** These words inside that message, document line or log row. A longer or shorter run does not match. */
@Serializable
@SerialName("phrase")
public data class Phrase(
    val of: Target,
    val words: String,
) : Target {
    init {
        require(words.isNotBlank())
    }
}

/**
 * Several things in no order, each once. An option may ask for [enough] of them: three of five true letters prove a hand.
 * One that was not declared spoils them all.
 */
@OptIn(ExperimentalSerializationApi::class)
@Serializable
@SerialName("set")
public data class SetOf(
    @Serializable(with = FrozenSetSerializer::class)
    val items: Set<Target>,
    @EncodeDefault(EncodeDefault.Mode.NEVER)
    val enough: Int = items.size,
) : Target {
    init {
        require(enough in ONE_THING..items.size)
    }
}

/** The player adds or sends nothing, and the question takes that for a reply. */
@Serializable
@SerialName("nothing")
public data object Nothing : Target

/** The information panel of a picture, a file, a message or an app, as distinct from the thing itself. */
@Serializable
@SerialName("details")
public data class Details(
    val of: Target,
) : Target

private const val ONE_THING = 1
