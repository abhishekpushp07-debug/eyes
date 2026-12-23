# ADR-0011 · One automatic save per title

A choice is final. Each title has one automatic slot. Players cannot rewind a choice by saving or loading manually. After an input the session writes an immutable snapshot to a temporary file, syncs it and replaces the slot atomically. A private backup protects the last good write.

The slot records the title, format and engine versions, timestamps, total play time, completed season results and the player's phone view. For the active episode it stores the episode key, initial carry and seed, indexed input journal, director snapshot, and both content and structure hashes. It stores no authored lines. The installed pack supplies the words.

| Installed episode | Recovery |
| --- | --- |
| Same content hash | Replay the journal from its initial facts, then restore the director and view. |
| Wording changed, structure hash unchanged | Replay against the new words and restore the same position. |
| Structure changed or an input no longer applies | Drop the active journal and director snapshot. Restart this episode from its original carry and seed. Show the notice below once. |

> An update restarted this episode, and you kept everything earned in earlier episodes.

Save the new starting point and consume the notice once. Never replay a finished episode to decide progression or revise its result. A history view may reconstruct chat items without awarding anything. A breaking change to an earlier earned ID requires a migration or restart agreement before publication.

## Pack compatibility

An optional structure digest in the episode header separates wording revisions from changes to playable paths. A missing digest retains the original v1 bytes. Readers can derive it from the installed episode. Default arguments keep existing source calls valid. The added data class field changes the generated JVM constructor and copy methods, so the compiler and runtime must be rebuilt together.
