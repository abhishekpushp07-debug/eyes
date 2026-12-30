package studio.app.walk.hands

import studio.app.walk.Asked
import studio.app.walk.Can
import studio.app.walk.Glass
import studio.app.walk.Lost
import studio.app.walk.SpokenGlass
import studio.app.walk.await
import studio.app.walk.button
import studio.app.walk.find
import studio.engine.social.Social
import studio.script.model.LexKeys
import studio.script.model.ir.Body
import studio.script.model.ir.CommentTarget
import studio.script.model.ir.PostTarget

/** The answer is a post. He opens it in its app and says that this is it. */
internal fun Glass.handInPost(
    asked: Asked,
    target: PostTarget,
) {
    openPost(asked) { it.id == target.id }
    sayThatThisIsIt(asked)
}

/** The answer stands under a post. A touch on the comment brings the way to say so. */
internal fun Glass.handInComment(
    asked: Asked,
    target: CommentTarget,
) {
    val post = openPost(asked) { post -> post.comments.any { it.id == target.id } }
    val said =
        post.comments
            .single { it.id == target.id }
            .line
            .said()
    val row = find("the comment") { Can.PRESS in it.can && it.tells(said) }
    val use = asked.words.text(LexKeys.EVIDENCE_USE)
    if (this is SpokenGlass) {
        // The post above has a word of the same name. Whoever hears it takes the action of the comment itself.
        act(row, use)
    } else {
        press(row)
        pause(OPENING)
        press(
            await("the word under the comment") {
                shown.firstOrNull { it.says(use) && Can.PRESS in it.can && it.bounds.top >= row.bounds.top }
            },
        )
    }
    pause(OPENING)
    confirm(asked)
}

private fun Glass.openPost(
    asked: Asked,
    match: (Social.PostView) -> Boolean,
): Social.PostView {
    aside(asked)
    asked.open(SOCIAL)
    pause(OPENING)
    val post = asked.posts().firstOrNull(match) ?: throw Lost("It does not stand in the feed")
    press(find("the post") { Can.PRESS in it.can && it.tells(post.line.said()) })
    pause(OPENING)
    return post
}

private fun Glass.sayThatThisIsIt(asked: Asked) {
    press(await("the button that hands it in") { button(asked.words.text(LexKeys.EVIDENCE_USE)) })
    // The phone asks once more, and does not take a double tap for a yes.
    pause(OPENING)
    confirm(asked)
}

private fun Social.Line.said(): String = (body as? Body.Text)?.text ?: throw Lost("It has no words any more")

private const val SOCIAL = "social"
