package studio.apps.social.feed

import studio.apps.social.SocialWords
import studio.script.model.words.P63Words

private const val NONE = 0

internal fun SocialWords.counts(print: SmallPrint): String = numbers(print).reduceOrNull(::joined).orEmpty()

/** Nobody is promised a post when only the app has said something. */
internal fun SocialWords.newer(posts: Int): String =
    if (posts == NONE) {
        this[P63Words.FEED_NEWER_LINE]
    } else {
        counted(posts.toLong(), P63Words.FEED_NEWER_ONE, P63Words.FEED_NEWER_COUNT)
    }

/** Nobody may know how long it is. Then it is a clip and no more is said. */
internal fun SocialWords.clip(length: String): String =
    if (length.isEmpty()) this[P63Words.CLIP_ALONE] else this[P63Words.CLIP, "length" to length]

/** The minute stands on the rail already. The day is added when it was another one. */
internal fun SocialWords.edited(change: Change): String = dated(this[P63Words.EDITED], change)

internal fun SocialWords.gone(change: Change): String = dated(this[P63Words.GONE], change)

/** A picture that nobody has described is still one. */
internal fun SocialWords.spoken(picture: Picture): String =
    if (picture.words.isEmpty()) {
        this[P63Words.A11Y_PICTURE_ALONE]
    } else {
        this[P63Words.A11Y_PICTURE, "words" to picture.words]
    }

/** In the order of the eye: who and when, the words, the picture, and then what the app knows. */
internal fun SocialWords.spoken(post: PostFace): String {
    val said = post.said
    val writer = this[P63Words.A11Y_POST, "name" to post.from.name, "time" to post.stamp.minute]
    val parts = listOf(writer, said.words, said.picture?.let(::spoken), said.clip?.let(::clip))
    return (parts + numbers(post.print) + changes(post.print))
        .filterNotNull()
        .filter(String::isNotEmpty)
        .reduce(::spoken)
}

/** What has become of it since. */
internal fun SocialWords.changes(print: SmallPrint): List<String> =
    listOfNotNull(
        print.edited?.let { this[P63Words.A11Y_EDITED, "time" to dated(it.minute, it)] },
        print.gone?.let { this[P63Words.A11Y_GONE, "time" to dated(it.minute, it)] },
        if (print.kept) this[P63Words.KEPT] else null,
    )

internal fun SocialWords.spoken(note: NoteFace): String =
    if (note.stamp.minute.isEmpty()) note.words else spoken(note.stamp.minute, note.words)

/** Nothing is said about a number that nobody has given, and nothing about no comments. */
private fun SocialWords.numbers(print: SmallPrint): List<String> {
    val comments = print.comments.takeIf { it > NONE }?.toLong()
    return listOfNotNull(
        print.likes?.let { counted(it, P63Words.LIKE_ONE, P63Words.LIKE_COUNT) },
        comments?.let { counted(it, P63Words.COMMENT_ONE, P63Words.COMMENT_COUNT) },
    )
}

private fun SocialWords.dated(
    what: String,
    change: Change,
): String = if (change.day.isEmpty()) what else joined(what, change.day)
