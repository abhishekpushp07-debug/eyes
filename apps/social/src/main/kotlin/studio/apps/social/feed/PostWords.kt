package studio.apps.social.feed

import studio.apps.social.SocialKeys
import studio.apps.social.SocialWords

private const val NONE = 0

internal fun SocialWords.counts(print: SmallPrint): String = numbers(print).reduceOrNull(::joined).orEmpty()

internal fun SocialWords.clip(length: String): String = this[SocialKeys.CLIP, "length" to length]

/** The minute stands on the rail already. The day is added when it was another one. */
internal fun SocialWords.edited(change: Change): String = dated(this[SocialKeys.EDITED], change)

internal fun SocialWords.gone(change: Change): String = dated(this[SocialKeys.GONE], change)

/** In the order of the eye: who and when, the words, the picture, and then what the app knows. */
internal fun SocialWords.spoken(post: PostFace): String {
    val said = post.said
    val print = post.print
    val writer = this[SocialKeys.SAY_POST, "name" to post.from.name, "time" to post.stamp.minute]
    val seen = said.picture?.let { this[SocialKeys.SAY_PICTURE, "words" to it.words] }
    val changes =
        listOf(
            print.edited?.let { this[SocialKeys.SAY_EDITED, "time" to dated(it.minute, it)] },
            print.gone?.let { this[SocialKeys.SAY_GONE, "time" to dated(it.minute, it)] },
            if (print.kept) this[SocialKeys.KEPT] else null,
        )
    val parts = listOf(writer, said.words, seen, said.clip?.let(::clip)) + numbers(print) + changes
    return parts.filterNotNull().filter(String::isNotEmpty).reduce(::spoken)
}

/** Nothing is said about a number that nobody has given, and nothing about no comments. */
private fun SocialWords.numbers(print: SmallPrint): List<String> {
    val comments = print.comments.takeIf { it > NONE }?.toLong()
    return listOfNotNull(
        print.likes?.let { counted(it, SocialKeys.LIKE_ONE, SocialKeys.LIKES) },
        comments?.let { counted(it, SocialKeys.COMMENT_ONE, SocialKeys.COMMENTS) },
    )
}

private fun SocialWords.dated(
    what: String,
    change: Change,
): String = if (change.day.isEmpty()) what else joined(what, change.day)
