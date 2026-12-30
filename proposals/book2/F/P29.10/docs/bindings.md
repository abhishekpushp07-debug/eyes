# Deadlines on a choice

Supply a positive integer number of seconds or a same-day clock such as `deadline = "06:00"`.
Only a clock can take an additional positive integer `seconds` override. The clock must follow
the choice and cannot pass the next timed main-line item. Retry questions cannot expire.

Set `onTimeout` to a unique, case-sensitive option label prefix. A wrong option also needs
`allowWrongTimeout = true`. Use `onTimeout = "none"` to pass without a selection or new flags.
The first option is index zero and remains a real selection.

For each reachable state, supply the same pack’s page count, completed pages, prior attempts and flags.
The no-selection walk requires a fresh blocking question, unopened valid page or ending lock.
It follows forward branches past optional questions, previously attempted questions, non-ending locks
and ordinary beats. It assumes valid beat contents and targets in an already lowered program.
It does not prove runtime effects, coverage of all incoming states or routes after a new block.
