package studio.ui.phone.shell

/** Capture once when a committed app page owns an ordinary recap. Read the mounted shell on every use. */
internal fun <R> ResumeAccess.pageReturn(mounted: () -> ShellController<R>?): () -> Boolean {
    val resumed = current
    val visit = mounted()?.pageVisit?.value ?: return { false }
    return { resumed() && mounted()?.pageVisit?.value === visit }
}
