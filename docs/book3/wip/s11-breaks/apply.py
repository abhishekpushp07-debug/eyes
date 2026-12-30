"""Breaks of the checker of S11, decision 27. None of these sets has run yet. The tables beside it break many rules with one compile and are the
better way: `../s13-tools/breaks.py <out> tables/model.py`, engine, compiler, sim; then `data.py <out> tables/simdata.py`; `logicrun.py <out> tables/logic.py`.
Run so far: model whole, engine until 12_noPicture. The others have never run, and data.py and logicrun.py neither.

apply.py <tree> check      every break still finds its line       apply.py <tree> <set>    puts a set in, saves the files first
apply.py <tree> back       brings the files back

Put one set in, run its tests with --continue: every named test has to be red for its own reason. Then `back`, and all green.
model      p.sh :script:model:test      FieldTest RaidRunTest FollowRunTest WatchRunTest WordsTest       P65.03, .08 to .11
engine     p.sh :engine:test            FieldAnswerTest KeptOrderTest FieldQueryTest                     P65.12, .13
compiler   p.sh :script:compiler:test   FieldBindingTest                                                 P65.14
sim        p.sh :sim:test               FieldFixtureTest FieldMovesTest SeasonCampaignTest               P65.15, .16, P75.03
sim2       p.sh :sim:test               SeasonFixtureTest                                                P75.01
panel      p.sh :panel:test             SeasonReachTest SaidOfEndingTest                                 P75.14, .15
logic      p.sh checkBuildLogic         StudioModulesTest CheckPurity.. LedgerCheck.. GateScope.. CheckReleaseContents.. SeasonGateTest   P65.01, .04 to .06, P75.18
app        g.sh :app:testDebugUnitTest  PluginWiringTest PhaseOrderTest                                  P65.02
surfaces, surfaces2   g.sh :surfaces:testDebugUnitTest   the classes of studio.surfaces.field            P65.17 to .20

P65.12 waits for the head of S02 (57735921d). Then: takesOrder() only where input.option is null, so that an accepted order is not judged again;
FieldTable.TABLE with picture = true (decision 60); ordering() in KeptOrder.kt drops a kept order that no longer fits the changed scene.
"""
import sys, shutil, json
from pathlib import Path
tree, name = Path(sys.argv[1]), sys.argv[2]
keep = tree / "build/kept-breaks"
SM="script/model/src/main/kotlin/studio/script/model/story/"; EN="engine/src/main/kotlin/studio/engine/field/"
SC="script/compiler/src/main/kotlin/studio/script/compiler/bind/"; SU="surfaces/src/main/kotlin/studio/surfaces/field/"
BL="build-logic/convention/src/main/kotlin/"
SETS={
"model":{ # P65.08 to .11
 SM+"Order.kt":[('if (target !is Target.Sequence || target.openTail) return null','if (target !is Target.Sequence) return null')],
 SM+"RaidRun.kt":[('it.arrives <= now }','it.arrives < now }')],
 SM+"FollowRun.kt":[('if (event == Event.NOTICED && times(event) == FIRST)','if (event == Event.NOTICED)')],
 "script/model/src/main/kotlin/studio/script/model/words/P65Words.kt":[('SLOW to Line("Aaram se chalo", "आराम से चलो"','SLOW to Line("Aaram se chalo", "Aaram se chalo"')], # .03
 SM+"WatchRun.kt":[('frame in it.from..it.to','frame in it.from until it.to')],
},
"engine":{ # P65.12, .13, and the compiler's .14
 SM+"FieldAnswers.kt":[('options[index].targets.any { end(it) == end }','options[index].targets.take(1).any { end(it) == end }')],
 EN+"KeptOrder.kt":[(' || status != SessionStatus.PLAYING) return viewState',') return viewState')],
 "engine/src/main/kotlin/studio/engine/query/Field.kt":[('brief.corners.take(if (over) gone else gone.inc())','brief.corners.take(gone.inc())')],
},
"compiler":{
 SC+"FieldSpec.kt":[('val hidden = sight.indices.filter { index -> sight.take(index).any { it.frame == sight[index].frame } }','val hidden = emptyList<Int>()'),
   ('FieldFault("$path.$name", TWIN).takeIf { twin }','FieldFault("$path.$name", TWIN).takeIf { twin && false }'),
   ('takeIf { runner.doors.isEmpty() }','takeIf { false }'),
   ('private const val LONG_ENOUGH = 4','private const val LONG_ENOUGH = 3')],
},
"sim":{ # .15, .16, P75.03
 "sim/src/test/kotlin/studio/sim/SeasonCampaignTest.kt":[('if (episode == FIRST) settled.clear()','if (episode == NONE) settled.clear()')],
 "titles/_fixtures/p65/seasons/s1/e1.bind.toml":[('from = 900\n','from = 901\n')],
 "sim/src/main/kotlin/studio/sim/FieldMoves.kt":[('raid { any(brief.doors.keys + null) }','raid { any(brief.doors.keys) }')],
},
"sim2":{ # P75.01: no road loses the clapper any more, and an ending has another name
 "titles/_fixtures/p75/seasons/s1/e1.story":[('"The tide comes up those steps, you know."','"The tide comes up those steps, you know." {CLAPPER}')],
 "titles/_fixtures/p75/book/_endings.json":[('"id": "hammer"','"id": "hamer"')],
},
"panel":{ # P75.14, .15
 "panel/src/main/kotlin/studio/panel/SeasonReach.kt":[('behind >= last.episode -> Reach.ENDED','behind == last.episode -> Reach.ENDED')],
 "panel/src/main/kotlin/studio/panel/SaidOfEnding.kt":[('Regex.escape(it.oneForm()) + POLITE','Regex.escape(it.oneForm())')],
},
"app":{ # P65.02
 "app/src/main/kotlin/studio/app/PluginWiring.kt":[('phase.gestures[it.kind] }','phase.gestures.values.firstOrNull() }')],
 "app/src/main/kotlin/studio/app/book3/PhaseWiring.kt":[('phases.foldRight<','phases.asReversed().foldRight<')],
},
"surfaces":{
 SU+"Shutter.kt":[('                    latest()\n                    waitForUpOrCancellation()\n','                    waitForUpOrCancellation()\n                    latest()\n')], # .17
 SU+"Walk.kt":[('words.text(P65Words.SIGHT).takeIf { over }','words.text(P65Words.SIGHT).takeIf { false }')], # .18
 SU+"UnitCards.kt":[('"${unit.sign} · ${minutes(unit.walk.getValue(door))}"','"${unit.sign} · ${minutes(unit.walk.values.first())}"')], # .19
 SU+"RunClock.kt":[('(if (fast && !end) QUICK else PLAIN)','(if (fast) QUICK else PLAIN)'), # .20
    ('step((now - before).coerceAtMost(LONGEST))','step(now - before)')],
 # as it was before the mends
 SU+"RaidScene.kt":[('plan.caught(unit, place + moved, map','plan.caught(unit, map.of(start) + moved, map')],
 SU+"Watch.kt":[('maxOf(elapsedMs, line.since(roll.kept))','elapsedMs')],
 SU+"RunLines.kt":[('again = it.who in out)','again = false)')],
},
"surfaces2":{ # a second round, one more rule each
 SU+"WatchScene.kt":[],
 SU+"FollowScene.kt":[('walk.close == true -> PlanLook.at(spot, NEAR)','walk.close == true -> PlanLook.at(spot, BETWEEN)')],
 SU+"UnitCards.kt":[('{ draft.post(unit, null) }','{ draft.pick(null) }')],
 SU+"RunStage.kt":[('private val OF_THE_DOOR = setOf(Event.OPEN, ','private val OF_THE_DOOR = setOf(')],
 SU+"Roll.kt":[('            left <= NONE -> {\n                Reply.FULL','            left < NONE -> {\n                Reply.FULL')],
},
"logic":{ # .01, .04, .06, P75.18
 BL+"CheckModuleGraphTask.kt":[('.maxByOrNull { it.length }','.minByOrNull { it.length }')],
 BL+"CheckReleaseContentsTask.kt":[(' && entry.method != ZipEntry.STORED) reject(',' && entry.method < 0) reject(')], # .05
 BL+"CheckPurityTask.kt":[('val more = if (shipped) "|$now|$chance" else ""','val more = ""')],
 BL+"LedgerCheckTask.kt":[('setOf("blocked", "waiting", "built")','setOf("blocked", "waiting")'),('it == "JVM" || it == "SIM"','it == "JVM"'),
    ('case.getElementsByTagName("skipped").length == 0','true')],
 BL+"GateScope.kt":[('if (join && files.any(aTitle::matches)) touched + COMPILER else touched','touched'),
    ('addAll(listOf("composeReportCheck", CLOCK_TEST, "koverVerify"))','addAll(listOf("composeReportCheck", CLOCK_TEST, "koverVerify", "ledgerCheck"))')],
 BL+"studio/build/SeasonGate.kt":[('title.set(providers.gradleProperty("studio.title").orElse(FIXTURE))','title.set(FIXTURE)'),
    ('                WRONG_USE -> throw GradleException("There is no compiled title ${title.get()}. Nothing was looked at.")\n','')],
},
}
if name == "back":
    for file in [f for f in keep.rglob("*") if f.is_file()]:
        shutil.copy2(file, tree / file.relative_to(keep)); (tree / file.relative_to(keep)).touch()
    shutil.rmtree(keep); print("back"); sys.exit()
assert not keep.exists(), "breaks are still in"
if name == "check":
    for sets, files in SETS.items():
        for file, pairs in files.items():
            t=(tree/file).read_text()
            for a,b in pairs:
                if t.count(a)!=1: print("??", sets, file, t.count(a), a[:70])
    print("checked"); sys.exit()
for file, pairs in SETS[name].items():
    if not pairs: continue
    p=tree/file; (keep/file).parent.mkdir(parents=True, exist_ok=True); shutil.copy2(p, keep/file)
    t=p.read_text()
    for a,b in pairs:
        assert t.count(a)==1,(file,a); t=t.replace(a,b)
    p.write_text(t)
print("in:", name)
