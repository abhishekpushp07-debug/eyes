package studio.script.model.ir

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** A post, a story or a reel, by its id. */
@Serializable
@SerialName("post")
public data class PostTarget(
    val id: String,
) : Target {
    init {
        require(id.isNotBlank())
    }
}

/** One comment by its id, so that a deleted or later one never moves it. */
@Serializable
@SerialName("comment")
public data class CommentTarget(
    val id: String,
) : Target {
    init {
        require(id.isNotBlank())
    }
}
