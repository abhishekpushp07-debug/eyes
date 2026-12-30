# Receipts on an outgoing stage line

Bind the player's resolved main line, sent option label or quoted speech. Omit both fields to retain the director's default. A silent option has no line to bind.

```toml
receipt = "read"
delayMs = 450
```

The proposed delay field measures nonnegative milliseconds. An omitted delay is zero. The final state is one of `sent`, `delivered` or `read`. A skin without ticks rejects `read`. If a complete receipt phrase in the narration disagrees with the requested state, resolve the warning before using the binding. This example documents the validation draft. The stage reader still needs to accept these fields.

For choices use the final option speech after overrides. A skip, an invalid index, or absent or blank
speech has no outgoing anchor. Neither the display label nor later dialogue can supply a missing line.
