package android.widget

import android.content.Context
import android.view.View
import android.view.ViewGroup

open class FrameLayout(context: Context) : ViewGroup(context) {
    class LayoutParams(width: Int, height: Int) : ViewGroup.LayoutParams(width, height)
}

class EditText(context: Context) : View(context) {
    var inputType = 0
    var imeOptions = 0
    fun setSingleLine() = Unit
}
