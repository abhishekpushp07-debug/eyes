package studio.ui.phone.shell

internal fun homeGesture(
    dx: Float,
    dy: Float,
    slop: Float,
): PhoneAction<Nothing>? = if (dy < -slop && -dy > kotlin.math.abs(dx)) PhoneAction.Home else null
