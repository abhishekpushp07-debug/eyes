# Revealing a story

The VM accepts an input and produces a complete step. The director consumes its ordered events.
Only the VM may choose a branch or grant evidence. The director owns the visible sequence number.
Within an episode it moves forward one item at a time, from zero to the latest sequence in the world.
Every published view must hide questions, endings and evidence that depend on a later item.

```text
IDLE -> REVEALING -> IDLE
           |  ^
           v  |
      WAITING_FOCUS
           |  ^
           v  |
        REVEALING <-> HOLDING
           |
           v
         ENDED
```

Any live state can enter PAUSED. Resume restores its work, restarting interrupted typing.
Hurry only completes a skippable wait. The UI observes state and may miss intermediate frames.
A cue is transient. A lock, notice or pending question is durable until the player acts.
Saving the reveal position never changes the VM journal or the answer it will produce.
