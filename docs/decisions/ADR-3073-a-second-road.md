# ADR-3073 · A second road, in a save of its own

Proposed by S15 on 29 December 2026 for Phase 73. The CTO's contract (`docs/book3/CONTRACT.md`) asks for it.

## Context

ADR-0011 gives each title one automatic save and says that a choice is final. Phase 73 lets a player go back to one of three
turns once the season is over and take the other road. If that used the first save, one tap would destroy what he has lived
through, and "a choice is final" would have been a lie while he played.

## Decision

1. ADR-0011 stays as it is for the first road. It has no command to rewind, before or after the end.
2. When everything is told, epilogue included, and not before, a replay may begin at a turn that the title names. It has a folder of its own with
   its own save and its own backup. The first save is opened by a type that can only read.
3. The replay is an ordinary save. It is made by cutting the finished one in the moment before the answer
   (`engine/.../ending/Cut.kt`): the inputs up to there, the seed and the state of that episode, and the episodes before it.
   Nothing of what came later is in it. Nothing else in the engine has to know that it is a replay.
4. If an update changed the script so that the old road no longer fits, the replay starts at the beginning of that episode and
   the player is told so.
5. There is one replay at a time. Beginning another one while one is unfinished asks first.
6. A short list beside it keeps the ids of the endings he has reached. It holds no text and no time.

## Consequences

"Delete my progress", the backup of the system and the check for a full disk have to know two folders. The first save stays the
same byte for byte, whatever happens to a replay; a test compares the bytes after a replay was begun, played, killed, finished
and deleted.

## Reversal

Delete the folder of the replay and the screen that opens it. The first save has never known of it.
