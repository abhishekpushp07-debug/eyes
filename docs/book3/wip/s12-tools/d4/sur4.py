from mut import *
B='surfaces/src/main/kotlin/studio/surfaces/timeline/'
C,O,S,F,W,N=[B+x+'.kt' for x in ('NightCoach','CoachOnBoard','NightSentences','NightFrame','NightWords','NightCanvas')]
M=[
(C,'seen || bare.isEmpty()',[('shown again','bare.isEmpty()'),('a night without silence uses it up','seen')]),
(C,'it.height >= FINGER',[('a stretch thinner than a finger','true')]),
(C,'still || fit.size < CHOICE',[('it moves though motion is off','fit.size < CHOICE'),('it points at the only one','still')]),
(C,'fit.minBy { it.to - it.from }',[('the longest','fit.maxBy { it.to - it.from }'),('the first','fit.first()')]),
(C,'leave()',[('the hand never leaves','check(true)')]),
(C,'(it - start) / MILLI',[('ten times as fast','(it - start) / (MILLI / 10)'),('ten times as slow','(it - start) / (MILLI * 10)')]),
(C,'(top + foot) / HALF',[('the finger at the upper end','top')]),
(C,'spot(hint.bare.lane, span.start) to spot(hint.bare.lane, span.endInclusive)',[('in the corner','Offset.Zero to Offset.Zero')]),
(O,'view.arrival == null && view.axis != null',[('while the night still falls','view.axis != null')]),
(O,'hint = null',[('his finger does not end it','check(true)')],('snapshotFlow { view.marks.pressed }.first { it }\n        ','\n    }')),
(O,'it.lane.id in shown',[('a thread that is not there','true')]),
(O,'axis.y(it.from) >= TOP && axis.y(it.to) <= axis.reach.height',[('a stretch out of sight','true'),('its end out of sight','axis.y(it.from) >= TOP'),('its beginning out of sight','axis.y(it.to) <= axis.reach.height')]),
(O,'desk.columns.thread(shown.indexOf(lane)).toFloat()',[('always the first thread','desk.columns.thread(0).toFloat()')]),
(O,'hint = null',[('gone and still there','check(true)')],('* density }, { ',' })')),
(S,'date.format().substringBeforeLast(\' \')',[('with the year','date.format()')]),
(S,'hours > NONE',[('0 hours','true')]),
(S,'rest > NONE || hours == NONE',[('1 hour 0 minutes','true'),('nothing for nothing','rest > NONE')]),
(S,'count == ONE',[('1 minutes','false')]),
(S,'dial.offset < NONE',[('fast is slow','dial.offset > NONE')]),
(S,'abs(dial.offset)',[('minus seven','dial.offset')]),
(S,'"clock" to clock(dial)',[('only the name','"clock" to dial.name')]),
(S,'if (sure) this else about(this)',[('about is not said','this'),('all is about','about(this)')]),
(S,'gap.after.isSure',[('the beginning is always sure','true')]),
(S,'at(gap.before)',[('the end is always sure','gap.before.at.clock.format()')]),
(S,'length(gap.minutes).orAbout(sure)',[('the length is always sure','length(gap.minutes)')]),
(S,'maxOf(first.at, second.at)',[('the earlier of two','minOf(first.at, second.at)')]),
(S,'first.isSure && second.isSure',[('one of them is enough','first.isSure || second.isSure'),('the first alone','first.isSure')]),
(S,'fact.at == fact.shown',[('always twice','false'),('never twice','true')]),
(S,'fact.at.date == fact.shown.date',[('another day unnamed','true')]),
(F,'view.strands(axis, desk.room)',[('laid while it is drawn','Strands(view.plan, axis.scale, desk.room)')]),
(W,'titles[index] ?: lay(night.notes[index].title(), letters.words).also { titles[index] = it }',[('titles measured in every frame','lay(night.notes[index].title(), letters.words)')]),
(W,'titles.indices.filter { titles[it] == null }.take(few)',[('all words at once','titles.indices.filter { titles[it] == null }')]),
(N,'NightWords(night, measurer, style.letters, room, columns.count == ALONE)',[('every word before the first picture','NightWords(night, measurer, style.letters, room, columns.count == ALONE).also { w -> while (w.warm(FEW)) check(true) }')]),
]
if __name__=='__main__':
    names=put(M); print(len(names))
    runner('surfaces/src/test/kotlin/studio/surfaces/timeline/BreaksD.kt','studio.surfaces.timeline','BreaksD',
      ['NightCoachTest','CoachOnBoardTest','NightSentencesTest','TimelinePluginTest','BigNightTest','BigNightGlassTest'],names,'/tmp/claude-0/s/764087482031/scratchpad/d4/sur4.txt')
