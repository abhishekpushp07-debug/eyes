package androidx.compose.ui.viewinterop

import android.widget.NumberPicker
import androidx.compose.ui.Modifier

val wheels = mutableListOf<NumberPicker>()

fun AndroidView(factory: (Unit) -> NumberPicker, modifier: Modifier, update: (NumberPicker) -> Unit) {
    val picker = factory(Unit)
    update(picker)
    check(picker.displayedValues.size == picker.maxValue + 1 && picker.value in 0..picker.maxValue)
    check(!picker.wrapSelectorWheel && !picker.isSaveEnabled)
    wheels.add(picker)
}
