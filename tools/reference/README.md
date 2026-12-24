# Reference tools

These are the authority for how scripts are read. Python 3, no dependencies.

- `ref_parse.py`: the owner's own parser (`parse.py`), unchanged. The Kotlin parser must produce the same tree.
- `ref_check.py`: the owner's own checker (`check.py`), with only its import line adapted. Prints 149 PASS and 0 FAIL on Episodes 1 to 6.
- `ref_semantics.py`: the reference implementation of Part 7.5 to 7.7 (event grammar, outcome segments, choice inference). Regenerates every table under `titles/_fixtures/golden/tareekh/`.
- `ref_sim.py`: a flag-level simulation of random seasons using the resolve rules of Part 7.7.

Run from the repository root:

    python3 tools/reference/ref_semantics.py titles/tareekh/seasons/s1 /tmp/golden
    python3 tools/reference/ref_check.py titles/tareekh/seasons/s1
    python3 tools/reference/ref_sim.py titles/tareekh/seasons/s1 4000

If a script file changes, regenerate the fixtures and commit them together with the change.
