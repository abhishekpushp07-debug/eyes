"""Breaks of P52.18 and P52.22, one name each. ZZ becomes a switch that is on only for BRK=<name>, so one compile serves all."""
import sys, os
root = sys.argv[1]
UI = 'ui/phone/src/main/kotlin/studio/ui/phone/'
M = [
 ('edge', UI+'shell/PhoneLook.kt', 'phones.size > ONE)', 'phones.size > ONE && !ZZ)'),
 ('names', UI+'shell/PhoneLook.kt', 'title.on(id).copy(', '(if (ZZ) title else title.on(id)).copy('),
 ('profile', UI+'shell/PhoneLook.kt', 'title.manifest.withPhone(look))', 'if (ZZ) title.manifest else title.manifest.withPhone(look))'),
 ('glow', UI+'shell/PhoneLook.kt', 'if (profile?.dark == false)', 'if (profile?.dark == false && !ZZ)'),
 ('cases', UI+'shell/PhoneLook.kt', 'cases[phones.indexOf(this).mod(cases.size)]', 'cases[if (ZZ) 0 else phones.indexOf(this).mod(cases.size)]'),
 ('own-case', UI+'shell/PhoneLook.kt', 'parsePhoneColor(look.case)?.let', 'parsePhoneColor(if (ZZ) "" else look.case)?.let'),
 ('set', UI+'phone/PhoneInHand.kt', 'LocalPhoneSets.current?.let { it(profile) } ?: own', 'LocalPhoneSets.current?.let { it(profile) }?.takeUnless { ZZ } ?: own'),
 ('bars', UI+'phone/PhoneInHand.kt', 'SystemBars(profile.dark)', 'SystemBars(profile.dark || ZZ)'),
 ('lock-wall', UI+'phone/PhoneInHand.kt', '(set.lock ?: LocalLockWallpaperImage.current)', '(set.lock.takeUnless { ZZ } ?: LocalLockWallpaperImage.current)'),
 ('lock-motion', UI+'phone/PhoneInHand.kt', '(set.motion ?: LocalLockWallpaperMotion.current)', '(set.motion.takeUnless { ZZ } ?: LocalLockWallpaperMotion.current)'),
 ('cues', UI+'phone/PhoneInHand.kt', 'installation.cues = set.cues', 'if (!ZZ) installation.cues = set.cues'),
 ('theme', UI+'phone/PhoneInHand.kt', 'PhoneTheme(profile) {', 'PhoneTheme(if (ZZ) installation.own.manifest.phone else profile) {'),
 ('local-title', UI+'phone/PhoneInHand.kt', 'LocalPhoneTitle provides turn.look.title', 'LocalPhoneTitle provides if (ZZ) installation.own else turn.look.title'),
 ('late-hand', UI+'phone/PhoneInHand.kt', 'remember(told, locked(), minute.value) { Phones.inHand(session.state.value) }', 'if (ZZ) told else remember(told, locked(), minute.value) { Phones.inHand(session.state.value) }'),
 ('unmet', UI+'phone/HandOverVoice.kt', 'val known = ', 'val known = ZZ || '),
 ('blank', UI+'phone/HandOverVoice.kt', 'known && label.isNotBlank()', 'known && (ZZ || label.isNotBlank())'),
 ('own-word', UI+'phone/HandOverVoice.kt', 'ContactKind.ME -> text(P52Words.TURN_OWN)', 'ContactKind.ME -> if (ZZ) text(P52Words.TURN_WHOSE, "name" to owner.name) else text(P52Words.TURN_OWN)'),
 ('back', UI+'phone/HandOverVoice.kt', 'before != null && before > hour', 'before != null && before > hour && !ZZ'),
 ('hour', UI+'phone/HandOverVoice.kt', 'val hour = Phones.inHand(frame)?.at ?:', 'val hour = Phones.inHand(frame)?.at.takeUnless { ZZ } ?:'),
 ('count', UI+'phone/HandOverVoice.kt', 'conversations.sumOf { it.unread }', 'conversations.sumOf { if (ZZ) 1 else it.unread }'),
 ('one', UI+'phone/HandOverVoice.kt', '        ONE -> text(P52Words.TURN_ONE)', '        if (ZZ) -1 else ONE -> text(P52Words.TURN_ONE)'),
 ('early', UI+'phone/HandOverVoice.kt', 'delay(HandOverMoment.SLEEP.untilMs)', 'if (!ZZ) delay(HandOverMoment.SLEEP.untilMs)'),
 ('no-focus', UI+'phone/HandOverVoice.kt', '            reader.requestFocus()', '            if (!ZZ) reader.requestFocus()'),
 ('no-way-in', UI+'phone/HandOverVoice.kt', 'lock?.let { onClick(it.label, it.unlock) }', 'lock?.takeUnless { ZZ }?.let { onClick(it.label, it.unlock) }'),
 ('past', UI+'phone/HandOverVoice.kt', 'installation.past = finished(installation.owner)', 'if (!ZZ) installation.past = finished(installation.owner)'),
 ('page-speaks', UI+'phone/HandOver.kt', 'if (play.moving) Modifier.clearAndSetSemantics { } else Modifier', 'if (play.moving && !ZZ) Modifier.clearAndSetSemantics { } else Modifier'),
 ('hour-speaks', UI+'phone/HandOver.kt', 'Box(page.clearAndSetSemantics { }.fromEdges())', 'Box((if (ZZ) page else page.clearAndSetSemantics { }).fromEdges())'),
 ('stays', UI+'phone/HandOver.kt', '    fun taken() {\n        line = null', '    fun taken() {\n        if (!ZZ) line = null'),
]
EXTRA = sys.argv[2] if len(sys.argv) > 2 else None
if EXTRA: exec(open(EXTRA).read())
seen = set()
for name, path, old, new in M:
    f = os.path.join(root, path); s = open(f, encoding='utf-8').read()
    n = s.count(old)
    if n != 1: print('MISS', name, n); continue
    s = s.replace(old, new.replace('ZZ', 'studio.ui.phone.brk("%s")' % name))
    open(f, 'w', encoding='utf-8').write(s); seen.add(name)
open(os.path.join(root, UI, 'Brk.kt'), 'w').write('package studio.ui.phone\n\ninternal fun brk(id: String): Boolean = System.getProperty("BRK") == id\n')
print(' '.join(n for n, *_ in M if n in seen))
