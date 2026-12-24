package studio.app

import studio.kernel.TitleId

/** Solo installations never restore a stale selection from a previous studio installation. */
internal fun initialRoot(
    solo: TitleId?,
    savedId: String?,
): RootState = if (solo != null) RootState.Booting(solo) else RootState.restore(savedId)
