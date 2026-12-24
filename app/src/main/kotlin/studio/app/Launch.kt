package studio.app

import studio.kernel.TitleId

internal val soloTitle: TitleId? = BuildConfig.SOLO_TITLE.takeIf(String::isNotEmpty)?.let(::TitleId)
