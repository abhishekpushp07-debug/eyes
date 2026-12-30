import sys
R='/home/user/w/b/script/compiler/src/main/kotlin/studio/script/compiler/'
open(R+'Brk.kt','w').write('package studio.script.compiler\n\ninternal fun brk(id: String): Boolean = System.getProperty("brk") == id\n')
B='studio.script.compiler.brk'
muts=[
# P52.09
('09a','check/PhoneFile.kt','file.value.devices.mapTo(mutableSetOf()) { it.owner }','(if (%s) mutableSetOf() else file.value.devices.mapTo(mutableSetOf()) { it.owner })'),
('09b','check/PhoneFile.kt','file.at("$TITLE[$row].guests[$place]")','file.at(if (%s) "$TITLE[0]" else "$TITLE[$row].guests[$place]")'),
('09c','check/PhoneLooks.kt','device.profile?.takeIf { phones.looksItsOwn(device.id) }','device.profile?.takeIf { %s || phones.looksItsOwn(device.id) }'),
('09d','check/PhoneLooks.kt','faults(look).filter { it.message !in told }','faults(look).filter { %s || it.message !in told }'),
('09e','check/PhoneCheck.kt','turn.device.owner == player && known.size > ALONE ->','turn.device.owner == player && (%s || known.size > ALONE) ->'),
('09f','check/PhoneCheck.kt','turn.device.owner != player && turn.holder == player ->','!%s && turn.device.owner != player && turn.holder == player ->'),
('09g','resolve/PhoneDevices.kt','.distinctBy { it.id }','.distinctBy { if (%s) it else it.id }'),
('09h','resolve/PhoneGround.kt','ground - written + own','(if (%s) ground else ground - written) + own'),
('09i','resolve/PhoneGround.kt','(OWNER to JsonPrimitive(owner))','(OWNER to JsonPrimitive(if (%s) title.owner else owner))'),
('09j','resolve/PhoneCast.kt','devices.find { it.owner == who } ?: devices.find { who in it.guests }','(if (%s) devices.findLast { it.owner == who } else devices.find { it.owner == who }) ?: devices.find { who in it.guests }'),
('09k','check/PhoneFile.kt','input.source.manifest.apps, phoneColorRoles','(if (%s) emptyList() else input.source.manifest.apps), phoneColorRoles'),
# P52.10
('10a','resolve/PhoneCast.kt','(chat.members - setOfNotNull(player, device.owner))','(chat.members - (if (%s) setOfNotNull(player) else setOfNotNull(player, device.owner)))'),
('10b','resolve/PhoneCast.kt','if (chat.kind == ThreadKind.CALL) return chat.members - device.owner','if (!%s && chat.kind == ThreadKind.CALL) return chat.members - device.owner'),
('10c','resolve/PhoneCast.kt','it.kind == ThreadKind.CALL && it.id == here.id','!%s && it.kind == ThreadKind.CALL && it.id == here.id'),
('10d','lower/PhoneRows.kt','times[item.ref].takeIf { item.ref in notes }','times[item.ref].takeIf { %s || item.ref in notes }'),
('10e','lower/PhoneRows.kt','if (road) visit = true else return true','if (road && !%s) visit = true else return true'),
('10f','lower/PhoneRows.kt','if (last == null || last == turn) return null','if (last == null || last == turn || (%s && last.device == turn.device)) return null'),
('10g','check/PhoneChats.kt','if (who == player) turn.device.owner else who','if (who == player && !%s) turn.device.owner else who'),
('10h','check/PhoneChats.kt','heading == null && contexts[item.ref] == Context.InScene','heading == null && (%s || contexts[item.ref] == Context.InScene)'),
('10i','check/PhoneOwner.kt','owner == player -> emptyList()','!%s && owner == player -> emptyList()'),
('10j','check/PhoneOwner.kt','scene.isAway(ref) || turn.holder == owner','(scene.isAway(ref) && !%s) || turn.holder == owner'),
('10k','resolve/PhoneScript.kt','(?=: \\")"','${if (%s) "" else "(?=: \\")"}"'),
('10l','check/PhoneCheck.kt','is Item.Note, is Item.ThreadSwitch, is Item.BranchOpen','is Item.ThreadSwitch -> %s\n            is Item.Note, is Item.BranchOpen'),
('10m','check/PhoneCheck.kt','if (scene.turn(first.ref) != null) return','if (%s || scene.turn(first.ref) != null) return'),
('10n','resolve/PhoneScript.kt','if (!event.kind.startsWith("group.") || names','if ((!%s && !event.kind.startsWith("group.")) || names'),
('10o','check/PhoneChats.kt','if (turn != last) heading = null','if (turn != last && !%s) heading = null'),
('10p','sem/StoryNotes.kt','if (item is Item.BranchClose && !inside) return item.ref','if (!%s && item is Item.BranchClose && !inside) return item.ref'),
('10q','resolve/PhoneCast.kt','(it.kind == ThreadKind.GROUP && device.owner !in it.members)','(it.kind == ThreadKind.GROUP && device.owner !in it.members)'),
# P52.11
('11a','resolve/PhoneClock.kt','!used || before < begin ||','!used || (before < begin && !%s) ||'),
('11b','resolve/PhoneClock.kt','maxOf(latest, floor?.at ?: latest)','(if (%s) latest else maxOf(latest, floor?.at ?: latest))'),
('11c','resolve/PhoneClock.kt','roads.takeIf { short.date != start.date }','roads.takeIf { !%s && short.date != start.date }'),
('11d','resolve/PhoneClock.kt','to.date != taken.date && taken - to >','!%s && to.date != taken.date && taken - to >'),
('11e','resolve/PhoneClock.kt','time !in block.from..block.to','(time < block.from || (time > block.to && !%s))'),
('11f','resolve/PhoneClock.kt','meanwhile?.taken.takeIf { ref in ends }','meanwhile?.taken.takeIf { !%s && ref in ends }'),
('11g','resolve/PhoneDate.kt','phrase.word == NIGHT && here','!%s && phrase.word == NIGHT && here'),
('11h','resolve/PhoneDate.kt','phrase.word == ANY_HOUR || here','(phrase.word == ANY_HOUR && !%s) || here'),
('11i','resolve/PhoneDate.kt','phrase.word == EARLY && hour < DAWN','phrase.word == EARLY && (%s || hour < DAWN)'),
('11j','check/PhoneMinutes.kt','it.turn.note != row.turn.note','(%s || it.turn.note != row.turn.note)'),
('11k','check/PhoneMinutes.kt','it.turn.device == row.turn.device','(%s || it.turn.device == row.turn.device)'),
('11l','check/PhoneMinutes.kt','.find { pack.meet(it.pc, row.pc) }','.find { %s || pack.meet(it.pc, row.pc) }'),
('11m','resolve/TimeResolver.kt','if (phones.changes(ref) && !phones.sets(ref)) floors.add(unsaid())','if (!%s && phones.changes(ref) && !phones.sets(ref)) floors.add(unsaid())'),
('11n','resolve/TimeResolver.kt','if (phones.used) warn(it)','if (%s || phones.used) warn(it)'),
('11o','resolve/PhoneClock.kt','road == null || other','%s || road == null || other'),
('11p','resolve/PhoneClock.kt','problem("The first phone takes','if (!%s) problem("The first phone takes'),
('11q','resolve/PhoneDate.kt','from.lastBefore(latest)','from.lastBefore(if (%s) latest + -1L else latest)'),
('11r','resolve/TimeResolver.kt','times[ref] = maxOf(time, floor?.at ?: time)','times[ref] = if (%s) time else maxOf(time, floor?.at ?: time)'),
('11s','check/PhoneMinutes.kt','listOfNotNull(note.ref, blocks[note])','listOfNotNull(note.ref, blocks[note].takeIf { !%s })'),
# P52.12
('12a','check/SameCheck.kt','copy.sender != first.sender ->','!%s && copy.sender != first.sender ->'),
('12b','check/SameCheck.kt','copy.people != first.people ->','!%s && copy.people != first.people ->'),
('12c','check/SameCheck.kt','chat?.members.orEmpty().toSet() - player + owner','(if (%s) chat?.members.orEmpty().toSet() - player else chat?.members.orEmpty().toSet() - player + owner)'),
('12d','check/SameCheck.kt','phones.add(copy.turn?.device?.id ?: copy.copy.thread)','phones.add(if (%s) copy.copy.thread else copy.turn?.device?.id ?: copy.copy.thread)'),
('12e','lower/SameMessages.kt','it.thread == target.thread && it.words == target.fragment','it.thread == target.thread && (%s || it.words == target.fragment)'),
('12f','lower/SameMessages.kt','it.value.flatMap(::forms).distinct()','it.value.flatMap(::forms).let { all -> if (%s) all else all.distinct() }'),
('12g','lower/SameMessages.kt','return if (this is Target.Sequence && openTail)','return if (!%s && this is Target.Sequence && openTail)'),
('12h','check/PhoneTurnsMaker.kt','rows.zipWithNext { _, again -> PhoneTurns.Copy(rows.first(), again) }','rows.zipWithNext { before, again -> PhoneTurns.Copy(if (%s) before else rows.first(), again) }'),
('12i','check/PhoneTurnsMaker.kt','episode.pack.ops[it] is Op.Say &&','(%s || episode.pack.ops[it] is Op.Say) &&'),
('12j','check/PhoneTurnsMaker.kt','rows.first(), rows.last())','rows.first(), if (%s) rows.first() else rows.last())'),
('12k','check/AwayCheck.kt','is Item.LedgerLine, is Item.Notif -> true','is Item.LedgerLine -> true\n            is Item.Notif -> !%s'),
('12l','check/AwayCheck.kt','setOf(EventKinds.NARRATION, EventKinds.LOCATION, EventKinds.CALL_DIALING, EventKinds.PERM_REQUEST)','(if (%s) setOf(EventKinds.NARRATION, EventKinds.CALL_DIALING, EventKinds.PERM_REQUEST) else setOf(EventKinds.NARRATION, EventKinds.LOCATION, EventKinds.CALL_DIALING, EventKinds.PERM_REQUEST))'),
('12m','check/AwayCheck.kt','EventKinds.CALL_DIALING, EventKinds.PERM_REQUEST))\n','EventKinds.CALL_DIALING, EventKinds.PERM_REQUEST).filterNot { it == EventKinds.PERM_REQUEST && %s }.toSet())\n'),
('12n','check/AwayCheck.kt','if (above == null || above.ref in phones) return null','if (%s || above == null || above.ref in phones) return null'),
('12o','check/PhoneTurnsMaker.kt','PhoneTurns(first.device.id, first.holder,','PhoneTurns(first.device.id, if (%s) first.device.owner else first.holder,'),
('12p','check/SameCheck.kt','val ref get() = copy.message.ref','val ref get() = copy.message.ref'),
('12q','sem/StoryNotes.kt','it is StoryNote.AwayEnd || it is StoryNote.Away || it is StoryNote.Phone','it is StoryNote.AwayEnd || (it is StoryNote.Away && !%s) || it is StoryNote.Phone'),
('12r','sem/StoryNotes.kt','notes.notes<StoryNote.AwayEnd>().filterNot { it.note.ref.line in ends }','notes.notes<StoryNote.AwayEnd>().filterNot { %s || it.note.ref.line in ends }'),
]
ids=[]
for i,f,a,b in muts:
    if a==b: continue
    s=open(R+f).read()
    n=s.count(a)
    if n!=1: print('!!',i,f,n); continue
    open(R+f,'w').write(s.replace(a,b.replace('%s',B+'("'+i+'")')))
    ids.append(i)
open('/tmp/claude-0/s/312586872466/scratchpad/ids','w').write(' '.join(ids))
print(len(ids))
