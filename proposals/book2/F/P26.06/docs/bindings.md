# Binding reference addendum

The examples in [Reading answer forms](book2/forms.md) are option targets. Keep all options together
for duplicate checks. Explicit nothing() belongs to one option. Omitting an option makes no selection.
Log rows are held. Do not infer row text from a displayed sort position.

Choose one of these examples per option. The first selects words in a previously reachable line,
the second selects two distinct items in either order, the third deliberately submits an empty
answer, and the fourth selects a file panel.

```toml
[[choice.option]]
at = "Words"
targets = ['phrase(line(note, 2), "blue tag")']

[[choice.option]]
at = "Pair"
targets = ['set(file(note), line(note, 2))']

[[choice.option]]
at = "Neither"
targets = ['nothing()']

[[choice.option]]
at = "Panel"
targets = ['details(file(note))']
```

These illustrate independent choices. A cross board with sets or explicit empty answers accepts
only those forms. Supply events as standalone anchors. Event membership in sets is unresolved.
