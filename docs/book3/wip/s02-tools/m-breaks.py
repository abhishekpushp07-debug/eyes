import os,shutil
S='/tmp/claude-0/s/083595511374/scratchpad/'
src='/home/user/w/m/script/compiler/src/main/kotlin'
dst=S+'w3/brk/src'
shutil.rmtree(S+'w3/brk',ignore_errors=True); shutil.copytree(src,dst)
R=dst+'/studio/script/compiler/'
open(R+'Brk.kt','w').write('package studio.script.compiler\n\ninternal fun brk(id: String): Boolean = System.getProperty("brk") == id\n')
muts=[
('lex-head','lex/Lexer.kt','.replace(head) { it.value.plain() }','.replace(head) { if (%s) it.value else it.value.plain() }','no other space is read'),
('lex-at','lex/Lexer.kt','.replace(head) {','.replace(if (%s) Regex("^[*!]\\\\p{Z}") else head) {','only the first space of an event'),
('lex-answer','lex/Lexer.kt','.plainAroundSpeech()','.let { if (%s) it else it.plainAroundSpeech() }','spaces of an answer'),
('speech-kept','sem/Quotes.kt','if (it.value.first() in DOUBLE) it.value','if (it.value.first() in DOUBLE && !%s) it.value','spaces of a speech are changed'),
('danda-beat','sem/Beats.kt','[$STOPS]) ($aliases)','[${if (%s) ".!?…" else STOPS}]) ($aliases)','the Hindi stroke in an answer'),
('danda-owner','resolve/PhoneScript.kt','|$BEGINS(?:$names)','|${if (%s) BEGINS.replace("।", "") else BEGINS}(?:$names)','the owner behind the stroke'),
('danda-guest','check/PhoneOwner.kt','[$STOPS] )','[${if (%s) ".!?…" else STOPS}] )','a guest behind the stroke'),
('quote-owner','resolve/PhoneScript.kt','(?=: [$DOUBLE])','(?=: [${if (%s) "\\"" else DOUBLE}])','bent quotes of the owner'),
('typing-plain','resolve/PhoneScript.kt','return text.plain().replace(people.first() + TYPING, YOU_TYPE)','return (if (%s) text else text.plain()).replace(people.first() + TYPING, YOU_TYPE)','the owner types with another space'),
('group-plain','resolve/PhoneScript.kt','return text.plain().replace(Regex(','return (if (%s) text else text.plain()).replace(Regex(','the owner adds somebody with another space'),
('event-plain','sem/EventGrammar.kt','listOf(body, body.plain())','listOf(body, if (%s) body else body.plain())','an event with another space'),
('event-raw','sem/EventGrammar.kt','listOf(body, if','listOf(if (%s) body.plain() else body, if','a label loses its space'),
('header','parse/HeaderParser.kt','day.plain()','(if (%s) day else day.plain())','the date of the chapter'),
('devices','resolve/PhoneDevices.kt','.decodeToString()','.toString(if (%s) Charsets.ISO_8859_1 else Charsets.UTF_8)','is there a PHONE note'),
('note-plain','sem/NoteReader.kt','text.plain().trim()','(if (%s) text else text.plain()).trim()','a note with another space'),
('held-case','sem/NoteReader.kt','ignoreCase = true)\n\n/** Words','ignoreCase = !%s)\n\n/** Words','Held by'),
('note-spaces','sem/NoteReader.kt','it.replace(spaces, " ").trim()','it.replace(if (%s) Regex("^$") else spaces, " ").trim()','two spaces in a note'),
('note-hour-case','sem/NoteReader.kt','val hour = said.firstOrNull().orEmpty().lowercase()','val hour = said.firstOrNull().orEmpty().let { if (%s) it else it.lowercase() }','From 09:20'),
('timed-odd','sem/NoteReader.kt','timed.matches(it.lowercase())','(!%s || it.first().isDigit()) && timed.matches(it.lowercase())','an hour behind odd words'),
('days-twice','sem/NoteReader.kt','.takeIf { days.size <= ONE }','.takeIf { %s || days.size <= ONE }','two dates in one note'),
('days-place','sem/NoteReader.kt','place == NONE || it.isClear','%s || place == NONE || it.isClear','the next room behind other words'),
('days-other','sem/NoteReader.kt','|| it.kind == DayWord.OTHER }','|| (it.kind == DayWord.OTHER && !%s) }','a week later behind other words'),
('moment','sem/StoryNote.kt','&& moment.matches(word))','&& moment.matches(word) && !%s)','the same hour again'),
('moment-next','sem/StoryNote.kt','kind in listOf(DayWord.AGAIN, DayWord.LATER)','%s || kind in listOf(DayWord.AGAIN, DayWord.LATER)','the next hour is a day'),
('behind','sem/StoryNote.kt','"($TIME)") + BEHIND','"($TIME)") + (if (%s) "" else BEHIND)','the next day at home'),
('tomorrow','sem/StoryNote.kt','.ifEmpty { "day" }}" }','.ifEmpty { "day" }.let { if (%s) "day" else it }}" }','tomorrow morning'),
('following','sem/StoryNote.kt','.replace(following, "the next")','.replace(if (%s) Regex("^$") else following, "the next")','the following day'),
('other','sem/StoryNote.kt','            return DayWord.entries.firstNotNullOfOrNull','            return DayWord.entries.filter { it != DayWord.OTHER || !%s }.firstNotNullOfOrNull','a date it cannot set goes by'),
('clear','resolve/PhoneDate.kt','if (phrase?.isClear == false)','if (phrase?.isClear == false && !%s)','an unclear date counts'),
('night','resolve/PhoneDate.kt','phrase.word == NIGHT && here','!%s && phrase.word == NIGHT && here','the next night at three'),
('minutes-line','check/PhoneMinutes.kt','${last.ref.file}:${last.ref.line}','${last.ref.file}:${if (%s) place.ref.line else last.ref.line}','the wrong line is named'),
('minutes-last','check/PhoneMinutes.kt','}.sortedByDescending { it.at }\n        val before','}.let { l -> if (%s) l.sortedBy { it.at } else l.sortedByDescending { it.at } }\n        val before','not the latest minute is named'),
('guest-now','check/PhoneOwner.kt','it.comesNow() && cast.shows','!%s && it.comesNow() && cast.shows','a guest is seen typing'),
('guest-old','check/PhoneOwner.kt','&& !meta.dated','&& (%s || !meta.dated)','an old message of a guest'),
('guest-foreign','check/PhoneOwner.kt','|| foreign(op, said, cast, turn.holder)','|| (!%s && foreign(op, said, cast, turn.holder))','a guest in a chat without them'),
('guest-lock','check/PhoneOwner.kt','this is Op.Lock || (this is Op.Sys','(this is Op.Lock && !%s) || (this is Op.Sys','a guest on the glass'),
('shown','check/SameCheck.kt','&& copy.shown != first.shown ->','&& copy.shown != first.shown && !%s ->','two pictures'),
('half','check/SameCheck.kt','fault(it) ?: half(it)','fault(it) ?: (if (%s) null else half(it))','a picture on one phone only'),
('later','check/SameCheck.kt','.filter { split } + later,','.filter { split } + (if (%s) emptyList() else later),','a visit, and the phone later'),
('later-next','check/SameCheck.kt','hands.drop(index.inc()).flatten()','(if (%s) emptyList() else hands.drop(index.inc()).flatten())','the phone in the next chapter'),
('split','check/SameCheck.kt','before.line < open.ref.line)','(before.line < open.ref.line && !%s))','the phone was in the hand before'),
('no-road','check/SameCheck.kt','road.none { it.copy(negated = !it.negated) in road }','(%s || road.none { it.copy(negated = !it.negated) in road })','a road nobody takes'),
('mixed','check/SameCheck.kt','input.tree.episodes.flatMap { mixed(input, it) }','input.tree.episodes.flatMap { if (%s) emptyList() else mixed(input, it) }','too many mixtures are not told'),
('most','lower/SameMessages.kt','mixed.indexOf(MANY).dec()','mixed.indexOf(MANY).let { if (%s) it else it.dec() }','one more than can be mixed'),
('most-parts','lower/SameMessages.kt','else target.parts().firstNotNullOfOrNull(::most)','else if (%s) null else target.parts().firstNotNullOfOrNull(::most)','a set inside a sequence'),
('twins','check/SameCheck.kt','return twins.fold(seen)','return (if (%s) emptyList() else twins).fold(seen)','dashes by name'),
('toml-bent','read/TomlSource.kt','bent in rest ->','!%s && bent in rest ->','bent quotes in the file'),
('toml-comment','read/TomlSource.kt',".substringBefore('#')",".let { if (%s) it else it.substringBefore('#') }",'a comment is blamed'),
('phone-id','bind/StoryForms.kt','listOf("AssetId", "PlaceId",','listOf("AssetId", if (System.getProperty("brk") == "phone-id") "PhoneId" else "PlaceId",','the id of a phone'),
('apart','parse/MessageParser.kt','if (stuck.contains','if (!%s && stuck.contains','a mark without its space'),
]
ids=[]
for i,f,a,b,w in muts:
    p=R+f; s=open(p,encoding='utf8').read()
    n=s.count(a)
    if n!=1: print('BAD',i,n); continue
    if '%s' in b: b=b.replace('%s','studio.script.compiler.brk("'+i+'")')
    open(p,'w',encoding='utf8').write(s.replace(a,b)); ids.append((i,w))
open(S+'w3/brk/ids','w').write('\n'.join(i+'\t'+w for i,w in ids)+'\n')
print(len(ids),'breaks')
