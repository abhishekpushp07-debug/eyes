package studio.apps.social.find

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import kotlinx.collections.immutable.PersistentList
import studio.apps.social.Desk
import studio.apps.social.Heading
import studio.apps.social.PageBar
import studio.apps.social.SocialWords
import studio.apps.social.Way
import studio.apps.social.feed.days
import studio.apps.social.feed.rememberRail
import studio.apps.social.rememberWords
import studio.script.model.words.P63Words
import studio.ui.kit.Studio
import studio.ui.kit.a11y.liveRegion
import studio.ui.kit.components.Icon
import studio.ui.kit.components.Pressable
import studio.ui.kit.components.StudioLazyColumn
import studio.ui.kit.components.Text
import studio.ui.kit.icons.Icons
import studio.ui.phone.shell.PageBackHandler

private const val FULL = 1f
private const val ROW = "found"

/** Where the words [typed] stand, the newest first. [found] is null while he looks for nothing. */
@Immutable
internal data class FindFace(
    val typed: String = "",
    val found: PersistentList<FoundFace>? = null,
)

/** While he reads one of the things he found, [face] keeps the others, so that he comes back to them at once. */
@Composable
internal fun FindAt(
    desk: Desk,
    way: Way,
    face: MutableState<FindFace>,
    leave: () -> Unit,
) {
    val input = rememberTextFieldState()
    val typed = input.text.toString()
    LaunchedEffect(desk, typed) { face.value = desk.find(typed) }
    val gone = {
        face.value = FindFace()
        leave()
    }
    FindScreen(input, face.value, { desk.pages.leads(it.id)?.let(way::go) }, gone)
}

/** The feed with everything else gone: the same minutes, the same days, and an end. */
@Composable
internal fun FindScreen(
    input: TextFieldState,
    face: FindFace,
    open: (FoundFace) -> Unit,
    leave: () -> Unit,
) {
    val words = rememberWords()
    val rail = rememberRail()
    val style = remember(rail, words, face.typed) { FoundStyle(rail, words, face.typed) }
    val days = remember(face) { face.found.orEmpty().days { one -> one.stamp.day.ifEmpty { null } } }
    PageBackHandler(leave)
    Column(Modifier.fillMaxSize().background(Studio.colors.surface0)) {
        PageBar(words, leave) { Field(input, words) }
        Standing(words.standing(face))
        key(face.typed) {
            val found = face.found.orEmpty()
            StudioLazyColumn(found.size, { found[it].id }, { ROW }, Modifier.fillMaxSize()) { n ->
                Column {
                    days[n]?.takeIf { it != days.getOrNull(n.dec()) }?.let { Heading(it) }
                    FoundRow(found[n], style, open)
                }
            }
        }
    }
}

/** The keyboard comes with the page. Who comes back to what he found wants to read. */
@Composable
private fun RowScope.Field(
    input: TextFieldState,
    words: SocialWords,
) {
    val hint = words[P63Words.SEARCH_HINT]
    val focus = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    LaunchedEffect(focus) { if (input.text.isEmpty()) focus.requestFocus() }
    BasicTextField(
        input,
        Modifier.weight(FULL).focusRequester(focus).semantics { contentDescription = hint },
        textStyle = Studio.type.body.copy(color = Studio.colors.onSurfaceHigh),
        lineLimits = TextFieldLineLimits.SingleLine,
        cursorBrush = SolidColor(Studio.colors.accent),
        decorator = { field ->
            Box(contentAlignment = Alignment.CenterStart) {
                if (input.text.isEmpty()) Text(hint, color = Studio.colors.onSurfaceMedium)
                field()
            }
        },
    )
    if (input.text.isEmpty()) return
    val clear: () -> Unit = {
        input.clearText()
        focus.requestFocus()
        // He may have put it away to read, and then the field has the focus already.
        keyboard?.show()
    }
    Pressable(
        clear,
        description = words[P63Words.SEARCH_CLEAR],
    ) { Icon(Icons.Close, null, tint = Studio.colors.accent) }
}

/** Only a change is read out by itself, so the line stands here before there is anything to tell. */
@Composable
private fun Standing(line: String) {
    val size = Studio.dimens
    Text(
        line,
        Modifier.fillMaxWidth().padding(horizontal = size.space16, vertical = size.space8).liveRegion(polite = true),
        Studio.type.label,
        Studio.colors.onSurfaceMedium,
    )
}

private fun SocialWords.standing(face: FindFace): String {
    val found = face.found ?: return ""
    if (found.isEmpty()) return this[P63Words.FIND_NOWHERE, "words" to face.typed.trim()]
    return this[P63Words.SEARCH_FOUND, "count" to found.size.toString()]
}
