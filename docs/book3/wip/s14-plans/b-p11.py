"""P70.11 broken: each row changes the practice title in the checkout one stands in, runs its tests and puts it back.
python3 docs/book3/wip/s14-plans/b-p11.py [numbers]   A check first: every text must stand there once."""
import glob, re, subprocess, sys
T = 'titles/_fixtures/p70/seasons/s1/'
S1, B1, S2, B2 = T + 'e1.story', T + 'e1.bind.toml', T + 'e2.story', T + 'e2.bind.toml'
BREAKS = [
    (S1, ' You let it. {HUSH}', ' You let it.', 'the silence leads nowhere: the window after the sentence is never open'),
    (S1, 'as you say." · Marsh writes it down. {LANE}', 'as you say." · Marsh writes it down.', 'letting her answer costs nothing'),
    (S1, '% IF ALL+QUIET+TWO-LANE | Struck', '% IF ALL+QUIET+TWO | Struck', 'two rulings are read one after the other'),
    (S1, 'you never got to see. {QUIET}', 'you never got to see.', 'the right paper at the right moment does nothing'),
    (B1, '"against(stamp, pin(P01))"', '"against(stamp, pin(P03))"', 'the table takes the label where the receipt is right'),
    (B1, "id = \"stamp\"\nfrom = 'text(\"It has never been a minute out.\")'", "id = \"stamp\"\nfrom = 'text(\"It runs fast.\")'", 'the paper is laid against a sentence she never says on that road'),
    (B1, 'voices = { P01 = "odell", P02 = "odell",', 'voices = { P01 = "odell", P02 = "marsh",', 'her stamp and her register are two voices'),
    (B1, 'until = \'event("10:26 · Fenn: "Then it stands")\'', 'until = \'event("Miss Odell folds")\'', 'the second window shuts before he can act'),
    (B1, 'deadline = 8\n', '', 'the objection waits for ever'),
    (B1, 'words = "The charge is cut to ninety.", when = "PART"', 'words = "The charge is cut to ninety.", when = "PART+TWO"', 'the record calls a cut charge something else than Marsh does'),
    (B2, 'words = "Charged, at one minute to six.", when = "SIGNED"', 'words = "Charged, at one minute to six.", when = "SIGNED+TALKED"', 'she signs, and the record says that she is free'),
    (B2, 'until = "4 Mar 2028, 06:00" }', 'until = "4 Mar 2028, 07:00" }', 'the clock of the cell runs an hour longer than the door'),
    (S2, 'brought me soup." {CHAIR}', 'brought me soup."', 'the custody sheet proves nothing'),
    (S2, '% IF -SIGNED | Time', '% IF CHAIR-SIGNED | Time', 'the sergeant does not come on one road'),
    (B2, "from = 'text(\"Friday night, a quarter past ten.\")'", "from = 'text(\"Would have. Thank you.\")'", 'the sheet is laid against words that fall on one road only'),
    (S2, '% IF KEY | Your own question comes back', '% IF KEY+HUSH | Your own question comes back', 'a branch across the evenings that nobody ever reads'),
]
only = [int(n) for n in sys.argv[1:]] or range(len(BREAKS) + 1)
for f, a, *_ in BREAKS:
    assert open(f).read().count(a) == 1, (f, a)
for n in only:
    f, a, b, words = BREAKS[n - 1] if n else (S1, '= EP 1', '= EP 1', 'nothing changed')
    was = open(f).read()
    for old in glob.glob('*/build/test-results/test/*.xml') + glob.glob('script/compiler/build/test-results/test/*.xml'):
        subprocess.run(['rm', '-f', old])
    try:
        open(f, 'w').write(was.replace(a, b))
        run = subprocess.run('WORKERS=2 tools/book3/p.sh --continue :sim:test --tests "*PracticeHearingTest" --tests "*SittingMovesTest" '
                             ':script:compiler:test --tests "*PracticeHearingTest" --tests "*SittingCheckTest"', shell=True, capture_output=True, text=True)
    finally:
        open(f, 'w').write(was)
    reds = []
    for x in glob.glob('sim/build/test-results/test/*.xml') + glob.glob('script/compiler/build/test-results/test/*.xml'):
        for m in re.finditer(r'<testcase name="([^"]+)" classname="[^"]*\.(\w+)"[^>]*>\s*<failure message="([^"]{0,260})', open(x).read()):
            reds.append(f'{m[2]}.{m[1]}: ' + m[3].replace('\n', ' '))
    tail = [l for l in run.stdout.splitlines() if l.startswith('exit')]
    print('RED  ' if reds else 'ALIVE', n, words, '|', tail[-1][:60] if tail else run.stdout[-200:], flush=True)
    for r in reds: print('        ', r[:330], flush=True)
