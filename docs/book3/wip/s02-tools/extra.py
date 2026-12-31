M += [
 ('dim', UI+'shell/StoryPhone.kt', 'if (installation.isOnePhone) palette else', 'if (installation.isOnePhone || ZZ) palette else'),
 ('dialog', UI+'shell/SurfaceDrawing.kt', 'Studio.lexicon.phoneName(installation)', '(if (ZZ) installation.title.manifest.phone.owner + "’s phone" else Studio.lexicon.phoneName(installation))'),
 ('found-open', UI+'phone/HandOver.kt', 'if (open) found = words else line = words', 'if (open && !ZZ) found = words else line = words'),
 ('found-lock', UI+'phone/HandOver.kt', 'val words = say(state.turn.hour)', 'if (!open && ZZ) return\n        val words = say(state.turn.hour)'),
 ('found-stays', UI+'phone/HandOver.kt', '            found = null\n', '            if (!ZZ) found = null\n'),
 ('found-late', UI+'phone/HandOver.kt', 'if (changes > NONE) return', 'if (changes > NONE && !ZZ) return'),
 ('found-stranger', UI+'phone/HandOverVoice.kt', '): String? =\n    Phones.ownerMet(title, frame, past)?.let', '): String? =\n    if (ZZ) text(P52Words.TURN_OTHER) else Phones.ownerMet(title, frame, past)?.let'),
 ('found-hour', UI+'phone/HandOverVoice.kt', 'whose(owner), time(now))', 'whose(owner), time(now).takeUnless { ZZ })'),
 ('recap-disc', UI+'phone/HandOverVoice.kt', '&& restoredRecap == null', '&& (restoredRecap == null || ZZ)'),
 ('recap-page', UI+'phone/HandOverVoice.kt', '&& director.recap?.page != true', '&& (director.recap?.page != true || ZZ)'),
]
