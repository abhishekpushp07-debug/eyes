from after import *
import runpy
run = runner(); R = 'origin/book3/s11'; SF = 'surfaces/src/main/kotlin/studio/surfaces/field'
sim = {b[0]: b[1:] for b in runpy.run_path('/home/user/examiner-out/proof/s11-tables/newsim.py')['BREAKS']}
logic = {b[0]: b[1:] for b in runpy.run_path('/home/user/examiner-out/proof/s11-tables/newlogic.py')['BREAKS']}
def lo(*names): return [(name, [logic[name]]) for name in names]
def of(*names): return [(name, [sim[name]]) for name in names]
breaks(run, 'P65.01', R, 'build-logic', ['StudioModulesTest'], *lo('01_shallowest', '01_anyEdge', '01_unresolved'))
breaks(run, 'P65.07', R, 'build-logic', ['StudioModulesTest'], *lo('01_pureEverything'), clean=False)
breaks(run, 'P65.05', R, 'build-logic', ['CheckReleaseContentsTaskTest'], *lo('05_compressed', '05_anyDepth', '05_onlyTitles'))
breaks(run, 'P75.18', R, 'build-logic', ['SeasonGateTest'], *lo('75.18_waitsIsGreen', '75.18_noPageAfterRed', '75.18_debtsForgotten'))
breaks(run, 'P65.16', R, ':sim', ['FieldMovesTest'], *of('16_onlyFirstWindow', '16_onlyUnderstood', '16_alwaysRight'))
breaks(run, 'P65.17', R, ':surfaces', ['WatchSceneTest', 'FieldPlayTest', 'FieldPluginTest'],
    ('X1 while the next picture loads he sees an older one as if it were now', [(f'{SF}/WatchScene.kt', 'if (id == sight.still) live = picture', 'live = picture')]),
    ('X2 a full roll does not say that it is full', [(f'{SF}/WatchScene.kt', '        left <= NONE -> words.text(P65Words.FULL)\n', '')]))
breaks(run, 'P65.18', R, ':surfaces', ['FollowSceneTest', 'FieldPlayTest'],
    ('X1 he can go on without having said how far away he stays', [(f'{SF}/FollowScene.kt', '(walk.way != null && walk.near != null)', '(walk.way != null)')]),
    ('X2 far looks chosen before he has chosen', [(f'{SF}/FollowScene.kt', 'walk.near == false, Modifier', 'walk.near != true, Modifier')]))
breaks(run, 'P65.19', R, ':surfaces', ['RaidSceneTest', 'FieldPlayTest'],
    ('X1 he moves a unit after the order was given', [(f'{SF}/RaidDraft.kt', 'if (given != null || away) return', 'if (away) return')]),
    ('X2 the door does not say who comes and when', [(f'{SF}/RaidScene.kt', 'draft.brief.units.filter { draft.posts[it.id] == door }', 'draft.brief.units.filter { draft.posts[it.id] == null && false }')]))
breaks(run, 'P75.03', R, ':sim', ['SeasonCampaignTest'], *of('75.03_notCleared', '75.03_stuckUnsaid', '75.03_signedSeed'))
proof.clean()
