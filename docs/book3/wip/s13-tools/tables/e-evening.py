#!/usr/bin/env python3
"""P69.15, the evening in one command. A shell script needs no compiler, so this table runs itself: e-evening.py [name ...]
Each break goes into a copy of episodes-in.sh in a tree of its own, and test_episodes_in.py runs against it. REV=<commit> takes both files from there.
A row may know more than one form of a rule; the first that fits is broken, and a rule that this version does not have is told as "not there"."""
import os, re, subprocess, sys, tempfile
from concurrent.futures import ThreadPoolExecutor
from pathlib import Path

ROOT = Path(__file__).resolve().parents[5]
SCRIPT, TEST = 'tools/book3/episodes-in.sh', 'tools/book3/test_episodes_in.py'
BREAKS = [
    # what was asked for
    ('title-any', ('$title =~ ^[a-z][a-z0-9_-]*$', '-n $title')),
    ('span-any', ('$span =~ ^([A-Za-z0-9_-]+\\.)?([0-9]+)-([0-9]+)$', '-n $span'), ('([0-9]{1,4})-([0-9]{1,4})$', '([0-9]*)-?([0-9]*)$')),
    ('runs-none', ('$runs =~ ^[1-9][0-9]*$', '-n $runs')),
    ('backwards', ('[ "$first" -le "$last" ] || usage', 'true')),
    ('more-words', ('*) if [ -z "$title" ]; then title=$1; elif [ -z "$span" ]; then span=$1; else usage; fi', '*) if [ -z "$title" ]; then title=$1; else span=${span:-$1}; fi')),
    ('path-relative', ('*) echo "$here/$1" ;;', '*) echo "$1" ;;')),
    ('octal', ('first=$((10#${BASH_REMATCH[3]}))', 'first=${BASH_REMATCH[3]}')),
    ('usage-elsewhere', ('self=$(realpath "$0")', 'self=$0')),
    # what lies there from yesterday
    ('page-stays', ('rm -f "$page"', 'true')),
    ('before-in-place', ('cp -r "$before" "$out/before"', 'ln -s "$(realpath "$before")" "$out/before"'), ('cp -rL "$before"', 'ln -s "$(realpath "$before")"')),
    ('before-link', ('cp -rL', 'cp -r')),
    ('before-lost', ('cp -rL "$before" "$out/next"', 'rm -rf "$out/before"; cp -rL "$before" "$out/next"')),
    ('before-nowhere', ('|| { echo "no compiled title: $before"; exit 2; }', '|| true')),
    ('build-fails', ('{ echo "studioc does not build, so nothing was asked"; exit 2; }', 'true')),
    ('build-never', ('bash tools/book3/p.sh :script:cli:installDist > /dev/null', 'false')),
    # what a yes is
    ('exit-ignored', ('if "$@" > "$log" 2>&1; then', '"$@" > "$log" 2>&1; if true; then'), ('if "$@" >> "$log" 2>&1 && said', '"$@" >> "$log" 2>&1; if said')),
    ('words-ignored', ('&& said "$through" "$log"', '')),
    ('error-line', ('! grep -q ": error " "$2" || return 1', '')),
    ('first-word-only', ('|| { echo "It ended and never said: $word" >> "$2"; return 1; }; done', '&& return 0; done')),
    ('goes-on', ('  finish "It stops here: $question The next step is for $who." 1', '  left=$((left + 1))')),
    ('stops-with-0', ('is for $who." 1', 'is for $who." 0')),
    ('who', ('; echo "NO    $question"', '; who=somebody; echo "NO    $question"')),
    ('why', ("tail -n 12 | sed 's/^/      /'", 'tail -n 0')),
    ('skip-not-counted', ('left=$((left + 1)); }', 'true; }')),
    ('skip-is-yes', ('| not asked: $2 | |"', '| yes | |"')),
    ('left-ignored', ('if [ $left = 0 ]; then', 'if true; then')),
    ('left-ends-0', ('were not asked." 3', 'were not asked." 0')),
    # the seven
    ('intake-never', ('if [ -n "$from" ]; then ask', 'if false; then ask')),
    ('intake-space', ('story intake "$from"', 'story intake $from')),
    ('intake-first', ('$episode[,.]"; done)', '$episode[,.]"; break; done)')),
    ('intake-prefix', ('$episode[,.]"', '$episode"')),
    ('needs-season', ('--episodes "$span"', '--episodes "$first-$last"')),
    ('needs-says', ('"^Episodes $first to $last are settled"', '"^Episodes $first to $last"')),
    ('media-exit', ('"$studioc" media "$title"', 'eval "\\$studioc media \\$title || true"')),
    ('diff-breaking', ('Writer must decide\\|', '')),
    ('diff-unread', ('\\|Unable to verify', '')),
    ('diff-exit', ('| tee /dev/stderr | {', '| tee /dev/stderr | cat | {'), ('"$now") || code=1', '"$now")')),
    ('diff-silent', ('[ -z "$lines" ] ||', '')),
    ('diff-restarts', ('(SAME|TEXT) "', '"')),
    ('diff-text', ('(SAME|TEXT) "', 'SAME "')),
    ('diff-any-episode', ('"^$episode (SAME|TEXT) "', '"(SAME|TEXT) "')),
    ('diff-octal', ('e$((10#${episode%.pack}))', 'e${episode%.pack}')),
    ('diff-folders', ('"$out/before" "$now"', '"$now" "$out/before"')),
    ('sim-first', ('--through "$last"', '--through "$first"'), ('--through "$place"', '--through "$first"')),
    ('sim-number', ('--through "$place"', '--through "$last"')),
    ('sim-season', ('${season:-[^ ]+}', '[^ ]+')),
    ('sim-episode', ('\\.e$last: $runs', '.*: $runs')),
    ('sim-seasons', ('.e$last: $runs seasons"', '.e$last: "')),
    ('sim-way', ("$'\\n'\"^Nothing stands in the way\"", '')),
    ('sim-runs', ('--runs "$runs"', '--runs 10000')),
    ('glass-first', ('"$walk" "$title" "$episode"', '"$walk" "$title" "$first"')),
    ('glass-red', ('"$episode" || return 1; done', '"$episode"; done'), ('> /dev/null || return 1; done', '> /dev/null; done')),
    ('glass-open', ('" 0 open$"', '"0 open"')),
    ('glass-exit', ('set -uo pipefail', 'set -u')),
    ('glass-season', ('&& [ "$place" != "$last" ]', '&& false')),
]


def tree(script, test):
    root = Path(tempfile.mkdtemp())
    (root / 'tools/book3').mkdir(parents=True)
    subprocess.run(['git', 'init', '-q', str(root)], check=True)
    (root / SCRIPT).write_text(script)
    (root / TEST).write_text(test)
    return root


def verdict(job):
    name, forms = job
    text, form = script, None
    if forms:
        form = next((form for form in forms if form[0] in script), None)
        if form is None:
            return name, 'not there'
        assert script.count(form[0]) == 1, f'{name}: stands {script.count(form[0])} times'
        text = script.replace(*form)
    done = subprocess.run([sys.executable, '-m', 'unittest', TEST], cwd=tree(text, test), text=True, capture_output=True)
    red = re.findall(r'^(?:FAIL|ERROR): (\w+)', done.stderr, re.M)
    return name, 'RED ' + '; '.join(red[:4]) if red else 'GREEN ' + (re.search(r'^Ran \d+', done.stderr, re.M) or ['?'])[0]


def read(path):
    rev = os.environ.get('REV')
    return subprocess.check_output(['git', 'show', f'{rev}:{path}'], cwd=ROOT, text=True) if rev else (ROOT / path).read_text()


script, test = read(SCRIPT), read(TEST)
jobs = [('CLEAN', ())] + [(name, forms) for name, *forms in BREAKS if not sys.argv[1:] or name in sys.argv[1:]]
with ThreadPoolExecutor(3) as pool:
    for name, said in pool.map(verdict, jobs):
        print(f'{name:20} {said}', flush=True)
