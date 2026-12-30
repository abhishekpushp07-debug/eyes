# P46.23 · Private weekly report

From this pocket with Python 3.10+ on a local POSIX checkout, run

```sh
(cd ops/report && python3 -B -m unittest discover -s tests)
python3 -B ops/report/weekly.py week.json local-index.json
```

The second command needs two local inputs. The tests create synthetic equivalents
in memory. Run from a trusted project root. Only build/weekly.html is written,
with owner-only permissions. Keep inputs and output private and outside version control.

- week.json has title, titleVersion, firstDay and daily. Concatenate the matching
  P46.10 foldDay rows for a seven-day window. Supply one final snapshot per day.
  Combine counts, never average daily medians. Time ranges follow P46.05 integer
  seconds. The final bucket has no upper bound.
- local-index.json has the same title and titleVersion and questions keyed by
  "episode.ordinal" with line and lastStep integers. Zero means no hint ladder.
  Rank by total final-step uses. Never upload the index.
- Optional stops maps episode to question to counts of stopped runs for the same
  closed cohort. An empty question map attests no stops. Optional sessions maps
  app version to total and crashed session counts. Optional groups takes the
  weekly P46.16 group list. Missing evidence stays unavailable. A crash report
  count cannot identify the number of affected sessions.

P46.10 sees completed runs only. No new telemetry is collected. The optional
denominators, real P40.19 join, completeness of daily snapshots, owner review and
integration remain open. Use only synthetic inputs in this draft.

On rollover, supply a complete replacement week. A group revised to zero reports
must lose its frame labels, even if all groups disappear. No previous week is
merged into the page. Invalid counts still leave the last valid page intact.
This is a local rendering rule. It does not reverse counts already aggregated.
