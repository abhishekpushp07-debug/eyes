package studio.script.model.story

import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.SerialInfo

/**
 * What an asset id in a story table names: a kind of file (`image`, `clip`, `place`, `bench`, `voice`, `model`), so that a
 * missing one gets its placeholder and stops a release, or [PAPER] for an entry of `files.toml`.
 */
@OptIn(ExperimentalSerializationApi::class)
@SerialInfo
@Target(AnnotationTarget.PROPERTY)
public annotation class Shows(
    val kind: String,
) {
    public companion object {
        public const val PAPER: String = "paper"
    }
}
