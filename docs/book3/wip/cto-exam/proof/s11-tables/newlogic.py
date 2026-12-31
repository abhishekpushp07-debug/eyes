"""Breaks on P65.01, .04 to .06 and P75.18 as they lie on book3/s11 4ecaa34b6."""
import runpy
OLD = runpy.run_path('/home/user/examiner-out/proof/s11-tables/oldlogic.py')
MODULE = OLD.get('MODULE')
TESTS = [t for t in OLD['TESTS'] if t != 'CheckModuleGraphTaskTest']
L, S, Y, G = OLD['L'], OLD['S'], OLD['Y'], OLD['G']
BREAKS = [b for b in OLD['BREAKS'] if b[0] not in ('04_onBuilt', '04_simUntested', '06_newTitle', '75.03_coverage')] + [
    ('04_onBuilt', L, 'laterMarks - setOf("blocked", "waiting")', 'laterMarks - setOf("blocked", "waiting", "built")'),
    ('04_noTestNamed', L, 'status == "done" && "JVM" in kinds && tests.isEmpty()', 'false'),
    ('04_twoHolders', L, 'rows.put(id, status) == null', 'rows.put(id, status) == null || true'),
    ('06_readers', S, 'files.any { it.startsWith(path) }', 'false'),
    ('06_products', S, 'makers.any(touched::contains)', 'false'),
    ('06_robotForgotten', S, '!titles && ":sim" !in modules', '!titles'),
    ('75.03_coverage', G + 'StudioCoveragePlugin.kt', '.addAll("finalCampaign", "seasonCampaign")', '.addAll("finalCampaign")'),
]
