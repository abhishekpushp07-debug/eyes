# S10, for section 7 of CONTRACT.md (decision 73)

One line for each type that Book 2 has under the same name: type, pocket, commit, word, why.

- `CallDef` in `script.model` · P64.01 · 325199bf0 · **keep ours** · thread, partner and written length are the same; ours stands beside the pack and adds no number to it.
- `CallRole` · P64.01 · 325199bf0 · **keep ours** · the same four names in the same order.
- `CallState` · P64.01 · 325199bf0 · **keep ours** · Book 2 knows idle, dialling, ringing, connected and ended. Ours adds the picture, what the clock on the line reaches, and whether a ring can be taken at all.
- `CallLog` · P64.10 · e8a605a4d · **keep ours** · another shape: rows, person as written, way, how often, length, phone. A length alone is a call like every other here, there is no kind `LengthOnly`. The screen of P28.13
  has to be read against ours; P64.17 shows it.
- `SpeechProfile` in `script.model` · P64.08 · ab98c9383 · **keep ours, on purpose** · other counting gives other lengths, and every spoken line would move. The sealed ranges come into ours. There must never be two of
  this function.
- `RealtimeSpan` · P64.01 · 325199bf0 · **keep ours** · it stands in the direction of the stage, so the pack gets no new number. The cap may be missing: then the evening goes at the player's own pace, its total is 0, and 0 means
  "no clock".
- `DeadlineState`, `SpanState` · P64.02, P64.03 · **replaced by** `TimePolicy.Deadline` and `TimePolicy.Span` · the same fields under one public name; each also says when it ends on the clock of the phone, so that a screen that opens
  late shows what is left.
- `TimePolicy` · P64.01 · 325199bf0 · **keep ours** · Standard, Extended, Untimed. In the settings the key is `clockTiming`, as Book 2 calls it, and `platform/src/test/fixtures/settings-with-clocks.json` is the file a later
  migration must be able to read.
- `Control` · P27.07 · not ours · **left out on purpose:** `CallStart`, `CallAnswer`, `CallEnd`. To take a call and to hang up are no answers in this engine: nothing about them stands in the save, and a call without words can be
  taken like every other. So P64 stands in for P28.09 and P28.16. Please give no other meaning to these three names.
