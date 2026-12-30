from mut import *
import comp3
B='script/compiler/src/main/kotlin/studio/script/compiler/'
C_,T,D,S,P=B+'book/BookCameras.kt',B+'book/TimelineReader.kt',B+'report/DaysReport.kt',B+'check/SceneWalk.kt',B+'check/PeopleLines.kt'
G=B+'CheckedSeason.kt'
M=comp3.M+[
(G,'source.manifest.seasons',[('this season stands before all','listOf(season) + (source.manifest.seasons - season)'),('the others are not read','listOf(season)')],('listOf(season) else ','')),
(G,'it.tree.season.id == season.id',[('always the first season','true')]),
(C_,"name.startsWith('/') || name.endsWith('/')",[('a camera without an id is offered','false')]),
(C_,'fast.isEmpty()',[('no wall: an empty list','false')]),
(C_,'seconds.toSet()',[('the first wall wins','setOf(seconds.first())'),('the last wall wins','setOf(seconds.last())')]),
(C_,'"${wall.word("id")}/${it.word("id")}" to it',[('every wall is the depot','"depot/${it.word("id")}" to it')]),
(C_,'seconds == RIGHT',[('a right clock is taken over','false')]),
(C_,'seconds % A_MINUTE != RIGHT',[('seconds are dropped','false')]),
(C_,'-seconds / A_MINUTE',[('fast is slow','seconds / A_MINUTE'),('always fast','-kotlin.math.abs(seconds) / A_MINUTE')]),
(T,'ways.size != LEAST',[('both ways are fine','ways.isEmpty()')]),
(T,'CAMERA in row',[('the camera wins over nothing','CAMERA in row && ways.size > LEAST')],('if (',') return cameras')),
(D,'where() == next.where()',[('two places are one stay','true')]),
(D,'lines.episode(it) == index',[('every page has everybody','true')]),
(D,'thread in calls',[('a call is written','false'),('everybody is on the phone','true')]),
(D,'words.ifBlank { "nothing to read" }',[('nothing between two dots','words')]),
(D,'people.isEmpty()',[('an empty page says nothing','false'),('always nobody','true')]),
(D,'date == pack.header.date',[('another day is not named','true'),('every day is named','false')]),
(S,'chapter.holder(chapter.ref(spot.pc)) ?: player',[('ME is one person on all phones','player')]),
(S,'if (op.from == player) me(spot) else op.from',[('ME writes as one person','op.from'),('everybody is the holder','me(spot)')]),
(P,'if (me != null && truth.lane.value == player.value) truth.copy(lane = me) else truth',[('the book keeps ME','truth'),('the book makes everybody the holder','if (me != null) truth.copy(lane = me) else truth')]),
]
C=comp3.C+['BookCamerasTest','studio.script.compiler.report.DaysReportTest','studio.script.compiler.check.SceneWalkTest']
if __name__=='__main__':
    names=put(M); print(len(names))
    runner('script/compiler/src/test/kotlin/studio/script/compiler/book/BreaksD.kt','studio.script.compiler.book','BreaksD',C,names,'/tmp/claude-0/s/764087482031/scratchpad/d4/comp4.txt')
