package studio.script.model.story

import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.SerialInfo

/**
 * What a plain text in a story table is: words the player reads, which one day exist in another language too, or with
 * `@Words(false)` a name, a code or a note that he never sees as it stands. An answer is never kept as such words, only as
 * an option and a place.
 */
@OptIn(ExperimentalSerializationApi::class)
@SerialInfo
@Target(AnnotationTarget.PROPERTY)
public annotation class Words(
    val read: Boolean = true,
)
