package studio.surfaces.field

import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.Stable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import studio.engine.query.Field
import studio.engine.session.SessionState
import studio.script.model.story.Order
import studio.ui.phone.shell.LocalToolMemory

/** A scene he is in the middle of: a watch, a walk or a plan. */
@Stable
internal sealed interface FieldPlay {
    /** What he has decided so far. The session keeps it after every step, and gives it back after a new start. */
    val order: Order

    /** The order as he gave it. From then on nothing can be changed. */
    val given: Order?

    val voices: Voices

    /** What lies in his hand and is not in the [order], in words and numbers that the phone can write down. */
    val left: List<Any?>

    /** A scene that was just opened lies as he [left] it. What does not belong to it is left out. */
    fun goOn(left: List<Any?>)

    fun give()

    /** Whether something passes in it by itself just now. */
    val runs: Boolean get() = false

    /** Where no clock runs he asks for the next moment himself. A walk has no clock at all. */
    fun next(run: Field.Run?): Unit = Unit

    /** Whether all that the order sets off was seen and heard. */
    fun over(run: Field.Run): Boolean = given != null && voices.heard >= run.calls().size

    /**
     * A raid is played out. A walk and a watch are already behind him, and only the calls are left to hear. In the
     * [slow] form nothing passes by itself, and only the voices are heard.
     */
    suspend fun tell(
        run: Field.Run,
        speak: Speak,
        slow: Boolean,
    ): Unit = voices.say(run.calls(), speak)
}

/**
 * The page goes when he looks into a chat or the settings: that costs him no picture and no second, and it gives him none
 * back. The order comes from the session, and what lies beside it from the memory of the phone.
 */
@Suppress("UNCHECKED_CAST") // The phone gives back what this very function handed to it.
internal fun fieldSaver(open: () -> FieldPlay): Saver<FieldPlay, Any> =
    Saver({ ArrayList(it.left) }, { left -> open().also { it.goOn(left as List<Any?>) } })

/** The form he has chosen himself. It holds for the scenes that come after this one too, so it is no part of a question. */
@Composable
internal fun chosenForm(frame: SessionState): MutableState<FieldForm?> {
    val form = remember { mutableStateOf<FieldForm?>(null) }
    val names =
        remember {
            Saver<MutableState<FieldForm?>, String>(
                { it.value?.name.orEmpty() },
                { name -> form.also { it.value = FieldForm.entries.find { one -> one.name == name } } },
            )
        }
    val kept = @Composable { val _ = rememberSaveable(saver = names) { form } }
    val memory = LocalToolMemory.current
    if (memory == null) kept() else memory.Page(frame, FORM, kept)
    return form
}

private const val FORM = "field:form"
