package studio.ui.phone.shell

/** A gesture previews the original destination and can commit at most once. */
internal class BackHandling<R>(
    private val start: PhoneUiState<R>,
) {
    private var active = true
    val target = PhoneReducer.backTarget(start)
    val destination = PhoneReducer.reduce(start, PhoneAction.Back)

    fun cancel() {
        active = false
    }

    fun commit(
        current: PhoneUiState<R>,
        handle: (BackTarget) -> Unit,
    ) {
        val valid = active && current === start
        active = false
        if (valid) handle(target)
    }
}
