H='surfaces/src/main/kotlin/studio/surfaces/hearing/'
U=H+'Hush.kt'; P=H+'HearingPlugin.kt'; S=H+'HearingScreen.kt'; T=H+'Table.kt'; L=H+'HearingPlace.kt'; R=H+'RecordType.kt'; A=H+'Answers.kt'
M='media/src/main/kotlin/studio/media/audio/TitleSound.kt'; W='app/src/main/kotlin/studio/app/book3/P70Wiring.kt'
RUN={'surfaces':'studio.surfaces','media':'studio.media','app':'studio.app.book3'}
OLD=['HushTest','InTheQuietTest','LaidInTimeTest']; ALL=OLD+['CompleteQuietTest']; WIDE=ALL+['ChainRowTest','ChainWaitsTest','HearingHeardTest']
BASE={'surfaces':WIDE+['HearingAnswersTest','HearingThumbTest'],'media':['HushedPlaceTest'],'app':['RoomSoundTest','AwayInTheQuietTest']}
s=lambda c: {'surfaces':c}; m={'media':['HushedPlaceTest']}; a={'app':['RoomSoundTest']}
BREAKS=[
(P,'if (hurried) turn.around.senses.land() else quiet(turn.view','if (hurried || (# && tender is Tender.Refused)) turn.around.senses.land() else quiet(turn.view','1 two proofs of one voice are refused at once: who hears the quiet knows that his proofs hold',s(WIDE)),
(P,'if (hurried) turn.around.senses.land() else quiet(turn.view','if (hurried || (# && tender == Tender.Unmoved)) turn.around.senses.land() else quiet(turn.view','2 (same place)',s(ALL)),
(P,'        val tender = reader.tender(now, items, line) { answer = it.target }\n','        val tender = reader.tender(now, items, line) { answer = it.target }\n        if (# && tender == Tender.Unmoved) turn.around.missed(now)\n','3 the bench says "Go on" before the quiet, for a useless paper only',s(ALL)),
(P,'turn.around.senses.land() else quiet(turn.view','{ if (!# || tender == Tender.Sent) turn.around.senses.land() } else quiet(turn.view','4 under a clock only a paper that counts knocks',s(ALL)),
(P,'HushSenses(sound(), LocalHapticPlayer.current)','HushSenses(sound(), LocalHapticPlayer.current.takeIf { !# })','5 his hand feels nothing when the paper lands',s(ALL)),
(U,'        } finally {\n            sound.rise()\n        }','            if (#) sound.rise()\n        } finally {\n            if (!#) sound.rise()\n        }','6 whoever goes in the quiet has a silent phone for the evening',{'surfaces':ALL,'app':['RoomSoundTest']}),
(U,'            pen.stopped = false\n            this.paper = null','            if (!# || way == END && !pen.stopped) pen.stopped = false\n            this.paper = null','7 (placeholder)',s(ALL)),
(R,'                last = withFrameMillis { it }\n            }\n        }','                if (!#) last = withFrameMillis { it }\n            }\n        }','8 after the quiet the rest of the line stands there at once',s(ALL)),
(U,'awaitPointerEventScope { while (true) awaitPointerEvent().changes.forEach { it.consume() } }','awaitPointerEventScope { while (true) awaitPointerEvent().changes.forEach { if (!#) it.consume() } }','9 the paper in flight does not take the touch (the node still lies on top)',s(ALL)),
(U,'            }.clearAndSetSemantics {},','            }.then(if (#) Modifier else Modifier.clearAndSetSemantics {}),','10 a screen reader still reads and marks the paper that lies before the bench',s(ALL)),
(S,'            PageBackHandler {}\n','            if (!#) PageBackHandler {}\n','11 Back in the quiet takes his paper away again',{'surfaces':ALL,'app':['AwayInTheQuietTest']}),
(P,'if (state.hush.paper != null || state.table.reading?.id','if ((state.hush.paper != null && !#) || state.table.reading?.id','12 a second paper is laid in the quiet of the first',s(ALL)),
(A,'        if (room.quiet()) return\n','        if (room.quiet() && !#) return\n','13 he answers in words while his paper lies there: two answers to one question',s(WIDE+['HearingAnswersTest','HearingThumbTest'])),
(L,'        if (state.hush.paper != null) return\n        proofs[place] = null','        if (state.hush.paper != null && !#) return\n        proofs[place] = null','14 he takes a proof out of the row in the quiet, and the bench rules on one that is gone',s(WIDE)),
(P,'            answer?.let(turn.host::submit)\n        }\n    }\n\n    private fun placeIn','            answer?.let(turn.host::submit)\n            if (#) answer?.let(turn.host::submit)\n        }\n    }\n\n    private fun placeIn','15 it is laid twice',{'surfaces':ALL,'app':['AwayInTheQuietTest']}),
(L,'        before = view\n','        before = view.takeIf { !# }\n','16 what arrives in the quiet stands on the page at once',s(ALL)),
(L,'            before = null\n            state.table.putBack()','            before = null\n            if (!#) state.table.putBack()','17 whoever leaves in the quiet does not find his paper again',{'surfaces':ALL,'app':['AwayInTheQuietTest']}),
(U,'            back()\n','            if (!#) back()\n','18 he is called away in the quiet, and the paper is not heard',{'surfaces':ALL,'app':['AwayInTheQuietTest']}),
(P,'            Studio.reduceMotion,\n','            Studio.reduceMotion && !#,\n','19 with less motion the paper flies all the same, and the quiet is long',s(ALL)),
(S,'paperOnItsWay(it, state.table.markOn(it.id), state.hush)','paperOnItsWay(it, state.table.markOn(it.id).takeIf { !# }, state.hush)','20 his stroke is gone from the paper while it flies',s(ALL)),
(P,'        val hurried = session.state.value.director.runsOut\n','        val hurried = !# && session.state.value.director.runsOut\n','21 the time runs out in the quiet, and his paper is lost',s(ALL)),
(U,'            pen.stopped = true\n            senses.land()','            pen.stopped = !#\n            senses.land()','22 the typing goes on in the quiet',s(ALL)),
(T,'    val papers: PersistentList<TablePaper> get() = pile.filter { it.id != given }','    val papers: PersistentList<TablePaper> get() = pile.filter { # || it.id != given }','23 his paper lies on the table and before the bench at once',s(ALL)),
(M,'atmosphere.setVolume(outputs.layer * outputs.tension * under(now))','atmosphere.setVolume(outputs.layer * outputs.tension * (if (#) duck.at(now) else under(now)))','24 the wind goes on in the quiet',m),
(M,'            beds.setVolume(ambient * under(now))\n            beds.change(id, fadeMs, now)','            beds.setVolume(ambient * (if (#) duck.at(now) else under(now)))\n            beds.change(id, fadeMs, now)','25 a bed that begins in the quiet is heard',m),
(M,'        hush.target(if (quiet) SILENT else UNITY, now, ms)','        hush.target(if (quiet && !(# && mix?.ambienceVolume != UNITY)) SILENT else UNITY, now, ms)','26 (volume)',m),
(W,'    override fun sink(ms: Int) = audio.hush(quiet = true, ms)','    override fun sink(ms: Int) { audio.hush(quiet = true, ms); if (#) audio.cue(Sounds.paper) }','27 it knocks a second time in the quiet',a),
(U,'            way = if (still) END else START','            way = if (still) END else START','28 (none)',s(ALL)),
]
BREAKS=[b for b in BREAKS if '(none)' not in b[3] and '(placeholder)' not in b[3] and '(volume)' not in b[3]]
# two breaks in one line: the second one takes the first one's text
for i,b in enumerate(BREAKS):
    if '(same place)' in b[3]:
        BREAKS[i]=(P,'(System.getProperty("studio.mutant") == "1") && tender is Tender.Refused)','(System.getProperty("studio.mutant") == "1") && tender is Tender.Refused) || (# && tender == Tender.Unmoved)','2 a paper that answers nothing has no quiet: right and wrong are told apart by it',s(ALL))
BREAKS+=[
(U,'            pen.stopped = false\n            this.paper = null\n        }','            if (!# || this.way < 0) pen.stopped = false\n            this.paper = null\n        }\n        if (#) pen.stopped = false','whoever leaves in the quiet finds a page on which nobody writes any more',s(ALL)),
(U,'    val lying: Boolean get() = paper != null && way == END','    val lying: Boolean get() = paper != null && way == END && !#','nobody can notice: only tests ask (control)',s(['HushTest'])),
(P,'            // Last, so that','            if (#) state.word = null\n            // Last, so that','the bench is not heard when it refuses his proofs after the quiet',s(WIDE)),
(L,'        proofs.fill(null)\n','        if (!#) proofs.fill(null)\n','what went before the bench still counts as hanging there',s(WIDE)),
]
