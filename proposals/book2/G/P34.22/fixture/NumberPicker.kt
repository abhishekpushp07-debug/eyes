package android.widget

/** Records native configuration and delivers indices, including delayed callbacks from a detached wheel. */
class NumberPicker(context: Unit) {
    var isSaveEnabled = true
    var isEnabled = true
    var maxValue = 0
    var value = 0
    var wrapSelectorWheel = true
    lateinit var displayedValues: Array<String>
    private lateinit var listener: (NumberPicker, Int, Int) -> Unit
    fun setOnValueChangedListener(callback: (NumberPicker, Int, Int) -> Unit) { listener = callback }
    fun change(index: Int) { listener(this, value, index) }
}
