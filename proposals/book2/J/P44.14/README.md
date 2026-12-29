# P44.14 · Achievement binding

Compiler draft after strict TOML decoding. Pass one map per achievement table,
with integers decoded as Long. The loader must reject duplicate keys, invalid
documents and unknown top-level data. Require a validated episode range,
exact text-key resolution and a clean P35.02 build from the same revision.

Each decoded row contains id, platformId, hidden (Boolean), nameKey,
descriptionKey and rule. Additional fields are closed by rule.

| Rule | Required extra field |
| --- | --- |
| episode | episode |
| season | none |
| firstUse | skill from P40.02 |
| allPins | episode |
| signedPage | episode |

Games-enabled titles require at least ten rows with unique ids in each
namespace. Four distinct milestones must be met on every episode-one route.
Repeated ids for the same milestone cannot inflate this count. One route
inventory comes from exhaustive compiler analysis. Supply an independently
derived map keyed by exactly those route ids with the milestones earned
inside episode one. Include first use only for an answered skill, and all
pins only for a nonempty grant with every pin held. Never trust title rows
to assert reachability. Missing or inconsistent evidence fails closed.
Partial inventory passed as complete cannot be detected by this function.

Run from this directory with JDK 21 and the P44.04 Kotlin and JUnit jars

```bash
JARS=/absolute/path/to/jars bash check.sh
```

Five JVM tests use decoded synthetic rows, two synthetic routes and a test
enum mirroring P40.02. The enum belongs outside compiler sources. Keep the
actual template, file reader, diagnostics, exact identifier grammar, text
catalogue, Skill mapping, authoritative route enumeration, P35.02, mini
title and production build open. No title data or platform calls are used.
