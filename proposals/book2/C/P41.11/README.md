# P41.11 · Tap controls for clock ranges, day pages, ordering and pictures

This draft targets the Book 1 surfaces at `5318a2bce38e7d2a08aaed51390d89613e977155`.
From here, set STUDIO to that checkout and use a JDK and Kotlin 2.x with Bash.

```sh
set -eu
src="$STUDIO/surfaces/src/main/kotlin/studio/surfaces"
kotlinc "$src"/cross/{OrderRow,CrossState}.kt "$src"/compare/CompareState.kt \
  "$src"/clock/{ClockModel,ClockSurface}.kt TapTwin.kt TapTwinTest.kt -include-runtime -d /tmp/tap.jar
java -jar /tmp/tap.jar
```

Use one Interval per clock answer with the same ClockModel of revealed rows
used by the clock. Both endpoints begin on the first displayed row. Offer four
localized buttons on focus or in the menu, one previous and next button per
endpoint, with distinct names matching their visible text. Read enabled for
each control and announce the current row at each endpoint, including its source.
Stepping never submits. The explicit submit action calls ClockSurface.begin and
finish, so reversed times and coincident rows follow the host. Close on dismissal.
Use a fresh binding after submitting or changing the model.

The day-page owner keeps WordBank, FillState and CommitPage inside the ledger
app. The Page callback contract takes immutable chips, an editable snapshot
supplier and the positional write action. A host with access to these types could
supply `bank.chips`, `{ if (commit.signed == null) draft.values else null }`
and `{ word, index -> draft.write(word, index) }`. Capture the displayed values
reference with the chip button. Bind the returned pick to each blank, including
occupied ones. Cancel on dismissal or a change to blank-first selection. Refresh
after every write, even a same-word overwrite. Close before replacing the page.
Keep signing separate. No app module dependency is added.

Keep the existing item and slot controls reachable from the menu or on focus.
Bind one `TapTwin.Order` to the current `CrossState.order`. Supply the displayed
revision to `item`. Bind the returned pick to the destination or remove buttons.
An attempt consumes its pick even when the destination is out of bounds. A replaced
pick, intervening edit, lock or retry invalidates the old action. Cancel the current
pick on dismissal and close the binding before leaving or replacing the question.
Refresh the controls after each edit. Commit stays with the board.

For comparison, use `TapTwin.Divider.Left.tap(wipe.fraction, wipe::set)` or
`Right` in the corresponding button callback. The five-percent step follows
`CompareSurface.kt` keyboard actions. The host owns the observed Wipe.

Expose all six Picture entries as named buttons on focus or in the menu. Use
localized visible labels as the accessible names. Supply the current SharedTransform,
the viewer's maximum scale and a positive step up to one fitted frame on each click.
Arrows move the image. Plus and minus double or halve scale around the centre,
clamping the pan so no blank edge enters the frame. Use that same transform for
drawing and image hit testing. Invalid bounds or steps leave it unchanged.

`TapTwinTest` compares all 16 clock row pairs with direct begin and finish,
including out-of-order times and two distinct rows at one time. Nine chip and
blank pairs check the positional callback, reuse, overwrite and unknown chip.
A replaced selection, changed draft, signing or closure blocks stale writes.
These are callback tests only. Compose and the ledger classes do not run here.

The same test compares 29 source and destination combinations at lengths 2, 3
and 4 against `OrderRow.move`, including equal evidence and placement identities.
It compares what `CrossState.commit` emits using the synthetic string builders from
Book 1 `CrossStateTest`. It also checks removal, edit races, retry and retirement.
The divider compares 34 changes against `CompareState.move` and checks bounds.
The picture checks compare inverse image coordinates with direct pan and zoom,
including a non-power-of-two maximum, overscroll and return to fit.

This is an isolated proposal. Keep the historical overlay separate because its
generic helper uses the same class name. P41.01, the P32.06 and P34.05 bindings,
Compose input and focus, the real target builders and mini-title drag comparisons
remain unverified. The inventory in [gestures.md](gestures.md) tracks the gaps.
