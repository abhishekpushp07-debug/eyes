# The story engine

The engine works on a checked episode pack and a value that represents the story so far.
There are three layers. Only the session faces the user interface.

```text
UI  <->  Session  <->  Director  <->  VM
         one writer    pacing        decisions
```

The VM decides what happens. A run advances from the cursor to a block.
An accepted input resolves that block or acts on a pending offer.
The VM returns a new world and a sequence of facts in story order.

The Director decides when to reveal those facts. It can change the pace without
changing the outcome. The Session owns the current value and journal. It serializes
commands, forwards inputs to the VM and exposes only the intended view to the UI.

## Invariants

- The VM never reads a clock. Its only source of randomness is the world's explicit `Rng`.
- A world is an immutable value. Readers can retain any snapshot without copying it.
- After initial execution each change comes from applying one accepted input.
- Rejected inputs leave both the previous world and the journal untouched.
- A runtime content problem becomes an `EngineFault` state. No exception escapes to the UI.
- Replaying the same start and journal against the same pack produces the same state.
- Only the VM constructs successor worlds. No presentation state belongs to the VM.

## Packages

| Package | Responsibility |
| --- | --- |
| `world` | Immutable story state and carry values |
| `vm` | Pure execution, operations, inputs and the journal |
| `director` | Visibility and pacing |
| `session` | One command stream and the public UI entry point |
| `query` | Read-only projections |
| `search` | Indexes of player-visible items |
| `save` | Snapshots, journal persistence and recovery |
