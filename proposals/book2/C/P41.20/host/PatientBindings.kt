package studio.ui.phone.notify

import studio.platform.a11y.SystemComfort

/** Host-only compatibility factory for callers passing the whole phone port. */
fun PatientTransients(phone: SystemComfort) = PatientTransients(phone::recommendedTimeoutMs)
