# P50.11 · Simplicity review on a fixed Kotlin inventory

This isolated extension imports the existing Book 1 scanner. Its CLI reads only selected Kotlin files under a trusted, stable project root. Use the path before `/src/` as the module. Count all selected files including tests. Lines include comments and blanks. The thresholds are strictly above 300 lines per file and 40 per function. Function lengths use the existing cleaned-source heuristic, including expression bodies. Check offsets, unsupported Kotlin syntax and overloads before changing code.

## Reproduce

Use Python 3.10+ with the standard library. From this proposal folder point `BASE` at the existing checkout of `1cf92e9a907fb828cc7dd5709eec35ccd75275c8`. No checkout edits are needed. This example runs the extension on a temporary, synthetic Kotlin source.

```sh
export PYTHONPATH="$PWD/tools:$BASE/tools"
python3 -B -m unittest discover -s tools -v
python3 -B -m unittest discover -s "$BASE/tools" -p test_loc_report.py -v
sample=$(mktemp -d)
mkdir -p "$sample/demo/src/main"
printf 'fun demo() {\n    println(0)\n}\n' > "$sample/demo/src/main/Short.kt"
python3 -B tools/loc_report_ii.py "$sample" demo/src/main/Short.kt
```

The example prints three lines for demo and no candidates. The tests include both sides of the file and function limits.

## Review data

Call `scan(root, paths)` with a Path and distinct slash-separated relative names. The result includes the SHA-256 of compact ASCII JSON containing sorted path and file SHA-256 pairs. Pass the result to `resolve(snapshot, source_sha256, rows)` only with independently measured data for those exact bytes. Each row starts with kind, relative path, one-based line and stable qualified symbol or arm ID. Counts follow in the order shown.

| Kind | Counts from the producer | Candidate |
| --- | --- | --- |
| interface | Real implementations, fake implementations | One real and no fake |
| public | Other modules using the declaration | Zero |
| branch | Executions of this arm | Zero |
| parameter | Resolved calls, distinct effective argument values | At least one call and exactly one value |
| type | Distinct callers, direct tests | Every manager, coordinator or policy suffix. One caller and no test requires folding. |

Supply detached counts with resolved defaults, overloads, variants, fakes and instrumentation. Names for types must end with the actual type name. Never substitute a matched token, a whole line hit or a missing measurement. Leave unknown rows out and record gaps separately. `observed_kinds` lists kinds supplied. It cannot establish completeness, freshness of other inputs, identity of a symbol or truth of the counts. A matching source digest cannot prove who ran the tests.

Use `compare(before, after, decisions)` on two snapshots of exactly the same paths. The caller must verify inventory completeness against the independent build manifest. Renames, file additions and removals need separate reconciliation. Each distinct candidate tuple from either snapshot needs one printable decision line. Record the change or why it stays. Identical tuples share a decision. Changed measurements or locations need fresh entries. The output includes both inventories' module totals, sparse candidate counts, signed net lines removed and remaining folds. Missing kinds are unknown. A missing type inventory gives null for remaining folds.

## Still open

P50.02, P50.04 and P25.15 remain prerequisites. Integrate with the approved CLI and actual resolved data only after authorization. Produce both real tables, review each finding and preserve every golden, hash and behavior through the full gate before any completion claim. No production scan, simplification, official report, gate or approval here.
