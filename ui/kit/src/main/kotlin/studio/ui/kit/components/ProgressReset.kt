package studio.ui.kit.components

public fun resetProgressDialog(
    titleName: String,
    dismiss: () -> Unit,
    confirm: () -> Unit,
): SystemDialog =
    SystemDialog(
        title = "Reset all progress?",
        body = "This deletes every choice and save for $titleName. You’ll start again at episode 1.",
        confirm =
            DialogAction("Reset") {
                dismiss()
                confirm()
            },
        secondary = DialogAction("Cancel", dismiss),
    )
