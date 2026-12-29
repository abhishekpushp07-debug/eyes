from pathlib import Path
import re
import unittest

DOCS = Path(__file__).resolve().parents[1] / 'docs'


class VideoDecisionTest(unittest.TestCase):
    def test_decision(self):
        text = (DOCS / 'decisions/ADR-0022-video.md').read_text(encoding='utf-8')
        for term in ('Proposed', 'P19.17', 'P23.07', 'P24.01', 'P19.08', ':media:video',
                     'VideoEngine.open(ClipRef)', 'ClipPlayback', 'H.264', 'P48.08', 'offline', 'unmetered Wi-Fi',
                     'words on screen', '2D strip', 'Phase 59', 'Phase 60', 'Phase 131'):
            self.assertIn(term, text)
        rows = [line.split(' | ')[1:3] for line in text.splitlines() if line.startswith('| ')][2:]
        self.assertEqual(rows, [['360 px', '8 MB per episode'], ['540 px', '24 MB per episode'],
                                ['540 px', '12 MB per title']])

    def test_route(self):
        page = DOCS / 'book2/video.md'
        text = page.read_text(encoding='utf-8')
        self.assertIn('(../decisions/ADR-0022-video.md)', text)
        steps = re.split(r'^(\d+)\. ', text, flags=re.MULTILINE)
        self.assertEqual(steps[1::2], list('1234567'))
        for step, key in zip(steps[2::2], ('source file', 'H.264', 'descriptions', 'tolerances',
                                          'companion', 'stills', 'region at a moment'), strict=True):
            self.assertIn(key, step)
