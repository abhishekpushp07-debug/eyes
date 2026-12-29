# P46.10 · Offline daily counts

Synthetic simulation only. Run from the archive root with Bash and Node 24. Copy the two
proposals into a disposable collector tree so the fold reads P46.09's generated schema.

```sh
set -eu
p=proposals/book2/L
d=build/l3/fold
mkdir -p "$d"/{src,test}
cp "$p"/P46.09/server/collector/src/{schema,index}.ts "$p"/P46.10/server/collector/src/aggregate.ts "$d/src/"
cp "$p"/P46.09/server/collector/test/collector.test.ts "$p"/P46.10/server/collector/test/aggregate.test.ts "$d/test/"
node --test "$d"/test/{collector,aggregate}.test.ts
```

`foldDay(day, rows)` consumes one day of stored `[day/id, compactJSON]` pairs. It returns
deterministic private counts by title, title version and episode, with one-based question
ordinals and zero-based option ordinals. Length, miss and hint bins start at zero. P46.05
sends only finished episodes, so these counts cannot establish abandonment. Diagnostic
objects are skipped. Duplicate list entries count once. Conflicting bytes, an invalid
usage row, a repeated answer or a decision without its matching answer invalidate the
whole snapshot. Discard a null result. Replace the same day's totals on a retry.
P46.09 checks shapes and can admit an incomplete sequence such as a lone start.
One such object can block a day. Before integration enforce the sequence at admission
or isolate malformed objects and withhold publication pending reconciliation.

`choiceDocument(totals)` returns null by default. Batch references cannot prove player
counts. A trusted source outside the reports would need to attest the distinct lower
bound for each decision in this exact snapshot and supply its full option count. Bind
the callback to one immutable snapshot. The cell fields alone cannot detect revised
input on the same day. Only the test provides a synthetic callback. Fewer
than 50 votes, missing evidence or a lower bound different from the vote count suppress
the decision. This also withholds shares if repeats could distort their denominator.
Never derive an attestation from IDs, vote totals or a field in a report.

Shares round independently to the nearest five percentage points, with ties up.
They may sum to a value other than 100. Include every option, even a zero, so the
shape does not reveal a first vote. The output omits counts, references, day and
question details. Empty or over-32-KiB documents are withheld. The size check assumes
the current ASCII registry. Rounding alone cannot guarantee protection from comparing
successive results. Publication needs a privacy review and an owner decision.

P46.09 and its dependencies, trusted day and storage, late arrivals and deletion races,
a daily scheduler, an approved contribution rule, publication and the 30-day raw-object
lifecycle remain open. P25.25, the approved P26.01 start, P42.25 GO and owner holds
still apply. No service, real report, deployment or acceptance is involved.
