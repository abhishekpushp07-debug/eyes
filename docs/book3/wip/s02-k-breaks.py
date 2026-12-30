import sys,os,shutil
S='/tmp/claude-0/s/312586872466/scratchpad/'
src='/home/user/w/b/script/compiler/src/main/kotlin'
dst=S+'brk/src'
shutil.rmtree(dst,ignore_errors=True); shutil.copytree(src,dst)
R=dst+'/studio/script/compiler/'
open(R+'Brk.kt','w').write('package studio.script.compiler\n\ninternal fun brk(id: String): Boolean = System.getProperty("brk") == id\n')
B='studio.script.compiler.brk'
muts=[
('m01','bind/StoryNames.kt','if (type == PHONE) {','if (type == PHONE && !%s) {','a phone id is any text'),
('m02','bind/StoryNames.kt',"'-' in text ||","('-' in text && !%s) ||",'a hyphen in an id is not told here'),
('m03','check/PhoneFile.kt','device.names.filterValues(String::isBlank)','device.names.filterValues { it.isBlank() && !%s }','blank saved name'),
('m03b','check/PhoneFile.kt','file.at("$TITLE[$row].names.$who")','file.at(if (%s) "$TITLE[$row]" else "$TITLE[$row].names.$who")','line of the blank name'),
('m04','check/PhoneCheck.kt','?: return AwayCheck.onOnePhone(input)','?: return if (%s) emptyList() else AwayCheck.onOnePhone(input)','AWAY on one phone'),
('m05','check/PhoneLooks.kt','.filter { it.message !in told }','.filter { %s || it.message !in told }','pale title told twice (09d)'),
('m06','check/PhoneMinutes.kt','as? Op.Say)?.meta?.dated == true','as? Op.Say)?.meta?.dated == true && !%s','a dated message counts as shown'),
('m07','check/PhoneMinutes.kt','(here.asSequence() + before)','(here.asSequence() + (if (%s) emptySequence() else before))','the chapter before is forgotten'),
('m07b','check/PhoneMinutes.kt','(past[phone].orEmpty() + shown)','((if (%s) emptyList() else past[phone].orEmpty()) + shown)','only the last chapter is remembered'),
('m07c','check/PhoneMinutes.kt','.map { it.pack.guard(it.pc) }.distinct()','.map { it.pack.guard(it.pc) }.let { g -> if (%s && first.pack != then.pack) listOf(null) else g }.distinct()','roads between chapters are not asked'),
('m08','check/SameCheck.kt','copy.media != first.media ->','!%s && copy.media != first.media ->','pictures'),
('m09','check/SameCheck.kt','copy.app != first.app ->','!%s && copy.app != first.app ->','app'),
('m10a','check/SameCheck.kt','missing(copy, first) || missing(first, copy) ->','(!%s && missing(copy, first)) || missing(first, copy) ->','later copy alone on a road'),
('m10b','check/SameCheck.kt','missing(copy, first) || missing(first, copy) ->'.replace('missing(copy, first) || missing(first, copy)','missing(copy, first)) || missing(first, copy)'),'missing(copy, first)) || (!%s && missing(first, copy)) ->','first copy alone on a road'),
('m11','check/SameCheck.kt','open != null && (turn == null || turn.note.ref.line < open.ref.line)','open != null && (%s || turn == null || turn.note.ref.line < open.ref.line)','a visit inside an IF is told'),
('m12','check/SameCheck.kt','if (alike) named(letter)','if (alike && !%s) named(letter)','letter by name'),
('m12b','check/SameCheck.kt',').filterNot { Character.getType(it) == Character.FORMAT.toInt() }',').filterNot { !%s && Character.getType(it) == Character.FORMAT.toInt() }','joining signs count as seen'),
('m13','lower/SameMessages.kt','== MANY) return onEachPhone(target)','== MANY && !%s) return onEachPhone(target)','every mixture'),
('m13b','lower/SameMessages.kt','copies.map { it.thread.phone }.distinct().mapNotNull { on(it, target) }','(if (%s) emptyList() else copies.map { it.thread.phone }.distinct()).mapNotNull { on(it, target) }','too many: only as asked'),
('m14','lower/SameMessages.kt','SetOf(it, minOf(enough, it.size))','SetOf(it, if (%s) it.size else minOf(enough, it.size))','one of two asks for both'),
('m14b','lower/SameMessages.kt','is Target.Sequence -> Target.Sequence(parts, openTail)','is Target.Sequence -> Target.Sequence(parts, openTail && !%s)','an open end is closed'),
('m16','resolve/PhoneDate.kt','if (here > latest) {\n                        "$from comes','if (here > latest && !%s) {\n                        "$from comes','far before'),
('m17a','sem/StoryNote.kt','.lowercase()\n','.let { if (%s) it else it.lowercase() }\n','capitals'),
('m17b','sem/StoryNote.kt','.replace(spaces, " ")','.replace(if (%s) Regex("^$") else spaces, " ")','two spaces'),
('m17c','sem/StoryNote.kt','.removeSuffix(".")','.removeSuffix(if (%s) "" else ".")','full stop'),
('m17d','sem/StoryNote.kt','.replace(bare, "$1the $2 $3")','.replace(if (%s) Regex("^$") else bare, "$1the $2 $3")','without the'),
('m17e','sem/StoryNote.kt','(day|morning|noon|afternoon|evening|night)\\\\b")','(day|morning|noon|afternoon|evening|night|${if (%s) "door" else "day"})\\\\b")','next door is a date'),
('m18a','resolve/PhoneScript.kt','Regex("$QUOTED|$BEGINS','Regex("${if (%s) "(?!)" else QUOTED}|$BEGINS','quoted words are changed'),
('m18b','resolve/PhoneScript.kt','|$BEGINS(?:$names)','|${if (%s) "(?<![\\\\p{L}\\\\p{N}])" else BEGINS}(?:$names)','owner found within another name in an answer'),
('m18c','resolve/PhoneScript.kt','it.value.endsWith(TYPING) -> YOU_TYPE','it.value.endsWith(TYPING) && !%s -> YOU_TYPE','typing in an answer'),
('m19a','resolve/PhoneScript.kt','if (event.kind == EventKinds.TYPING_START) return','if (event.kind == EventKinds.TYPING_START && !%s) return','typing line of the owner'),
('m19b','resolve/PhoneScript.kt','|| people.none { cast.means(it, device.owner) }) return text','|| (!%s && people.none { cast.means(it, device.owner) })) return text','typing line of anybody'),
('m19c','resolve/PhoneScript.kt','Regex("(?<!$LETTER)(?:$names)(?!$LETTER)")','Regex(if (%s) "(?<![\\\\p{L}\\\\p{N}])(?:$names)(?![\\\\p{L}\\\\p{N}])" else "(?<!$LETTER)(?:$names)(?!$LETTER)")','vowel signs'),
('m19d','resolve/PhoneScript.kt','people.sortedByDescending { it.length }','people.sortedByDescending { if (%s) -it.length else it.length }','shortest name first'),
('m20','check/PhoneReach.kt','to both in this chapter with','to both ${if (%s) "" else "in this chapter "}with','words of the refusal'),
# the thirteen rules
('g09k','check/PhoneFile.kt','input.source.manifest.apps, phoneColorRoles','(if (%s) emptyList() else input.source.manifest.apps), phoneColorRoles','apps of a phone'),
('g10b','resolve/PhoneCast.kt','if (chat.kind == ThreadKind.CALL) return chat.members - device.owner','if (!%s && chat.kind == ThreadKind.CALL) return chat.members - device.owner','one person on a call'),
('g10c','resolve/PhoneCast.kt','it.kind == ThreadKind.CALL && it.id == here.id','!%s && it.kind == ThreadKind.CALL && it.id == here.id','another name on the line'),
('g10f','lower/PhoneRows.kt','if (last == null || last == turn) return null','if (last == null || last == turn || (%s && last.device == turn.device)) return null','same phone, other hand'),
('g10h','check/PhoneChats.kt','heading == null && item.needsChat()','heading == null && (%s || item.needsChat())','a message opens the chat'),
('g11n','resolve/TimeResolver.kt','if (phones.used) warn(it)','if (%s || phones.used) warn(it)','roads of one phone'),
('g11q','resolve/PhoneDate.kt','from.lastBefore(latest)','from.lastBefore(if (%s) latest + -1L else latest)','again, zero minutes'),
('g12f','lower/SameMessages.kt','it.value.flatMap(::forms).distinct()','it.value.flatMap(::forms).let { all -> if (%s) all else all.distinct() }','each form once'),
('g12l','check/AwayCheck.kt','setOf(EventKinds.NARRATION, EventKinds.LOCATION, EventKinds.CALL_DIALING, EventKinds.PERM_REQUEST)','setOf(EventKinds.NARRATION, EventKinds.LOCATION, EventKinds.CALL_DIALING, EventKinds.PERM_REQUEST).filterNot { (%s && it == EventKinds.LOCATION) || (studio.script.compiler.brk("g12m") && it == EventKinds.PERM_REQUEST) }.toSet()','a place while away'),
('g12o','check/PhoneTurnsMaker.kt','PhoneTurns(first.device.id, first.holder,','PhoneTurns(first.device.id, if (%s) first.device.owner else first.holder,','first holder'),
('g12r','sem/StoryNotes.kt','notes.notes<StoryNote.AwayEnd>().filterNot { it.note.ref.line in ends }','notes.notes<StoryNote.AwayEnd>().filterNot { %s || it.note.ref.line in ends }','an end alone'),
]
out=open(S+'brk/ids','w')
bad=0
for i,f,a,b,w in muts:
    s=open(R+f).read(); n=s.count(a)
    if n!=1: print('NO MATCH',i,f,n); bad+=1; continue
    open(R+f,'w').write(s.replace(a,b.replace('%s',B+'("'+i+'")')))
    out.write(f'{i}\t{w}\n')
    if i=='g12l': out.write('g12m\ta permission while away\n')
print(len(muts),'bad',bad)
