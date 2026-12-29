package studio.platform.notify

internal val PublicArrival.contentDescription: String get() = listOf(titleName, label).joinToString("\n")
internal val ArrivalNotification.contentDescription: String get() = listOf(sender, line, subText).joinToString("\n")
