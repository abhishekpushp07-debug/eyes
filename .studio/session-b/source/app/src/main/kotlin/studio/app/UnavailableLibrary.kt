package studio.app

import studio.kernel.TitleId

/** A failed catalog read cannot establish whether a title is installed. */
internal fun unavailableLibrary(solo: TitleId?): RootState.Hub =
    if (solo == null) RootState.Hub() else RootState.Hub("This story couldn’t open.", solo)
