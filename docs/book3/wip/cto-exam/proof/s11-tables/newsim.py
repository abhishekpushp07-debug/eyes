"""Breaks on P65.15 and P65.16 as they lie on book3/s11 4ecaa34b6."""
import runpy
OLD = runpy.run_path('/home/user/examiner-out/proof/s11-tables/oldsim.py')
MODULE, TESTS, F = OLD['MODULE'], OLD['TESTS'], OLD['F']
BREAKS = OLD['BREAKS'] + [
    ('16_onlyUnderstood', F, 'listOf(scene.understood(), scene.guessed())', 'listOf(scene.understood())'),
    ('16_alwaysRight', F, 'options.getOrNull(option)?.result == ChoiceResult.RIGHT', 'true'),
]
