from after import *
run = runner(); R = 'origin/book3/s13'
F, N = 'sim/src/main/kotlin/studio/sim/FairMedia.kt', 'script/compiler/src/main/kotlin/studio/script/compiler/report/MediaNeed.kt'
breaks(run, 'P69.13', R, ':sim', ['FairMediaTest', 'CartStoryTest', 'ThroughEpisodeTest'],
    ('X1 a question he may leave open is never looked at', [(F, 'step.world.pending.optional + listOfNotNull', 'listOfNotNull')]),
    ('X2 a film sent as a message does not count as shown', [(N, ' + said + sent\n', ' + said\n')]),
    ('X3 a question that stands in no chat asks for a phone', [(F, 'it.phone == null || here == null || it.phone == here', 'it.phone == null || it.phone == here')]))
proof.clean()
