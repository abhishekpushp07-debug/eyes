from after import *
run = runner(); R = '124a9165d'; F = 'sim/src/main/kotlin/studio/sim/ThroughEpisode.kt'
breaks(run, 'P60.02', R, ':sim', ['ThroughEpisodeTest'],
    ('X1 answers behind a passage that nobody entered are held against the writer', [(F, '?.takeIf { report.ops[index][pc] } ?:', '?:')]),
    ('X2 the places he shut on purpose in a played episode are not heard', [(F, 'later.drop(episodes.size) }', 'later }')]),
    ('X3 the seasons that came in are those that came out', [(F, 'val entered = report.stops[index].values.sum()', 'val entered = report.stops[index].values.sum() - stuck.size')]))
proof.clean()
