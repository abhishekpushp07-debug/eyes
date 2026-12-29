# P41.11 · Tap controls for ordering, comparison and magnified pictures

This draft targets the Book 1 surfaces at `5318a2bce38e7d2a08aaed51390d89613e977155`.
From here, set STUDIO to that checkout and use a JDK and Kotlin 2.x with Bash.

```sh
set -eu
src="$STUDIO/surfaces/src/main/kotlin/studio/surfaces"
kotlinc "$src"/cross/{OrderRow,CrossState}.kt "$src"/compare/CompareState.kt \
  TapTwin.kt TapTwinTest.kt -include-runtime -d /tmp/tap.jar
java -jar /tmp/tap.jar
```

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

`TapTwinTest` compares 29 source and destination combinations at lengths 2, 3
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
