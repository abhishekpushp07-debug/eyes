# ADR-3058 · A stranger's phone, a picture that says when it was made

Proposed by S06 with Phase 58, 29 December 2026.

## Context

The player holds a phone that belongs to somebody else, for a few minutes and in custody. He opens its lock by thinking, looks at what he can,
and gives it back. A picture tells when, where and with what it was made, and that can contradict the message that brought it.

## Decision

1. **The purse counts looks, not seconds.** A first look at a conversation costs three minutes of the story, a paper two, a picture one. Looking
   again is free, and so is every way that leads there. The clock on the wall never runs against somebody who reads slowly.
2. **A look keeps no minute.** The minutes follow from the order of the looks and the rule of the examination. A save therefore holds only what was
   looked at, and a writer who mends the rule mends every running evening with it.
3. **A wrong try is a look.** It costs once what the lock says, whether it was typed or chosen as a reason. Only the right code is free
   (decision 70). After three misses the reasons stand there: nobody is locked out of a story.
4. **No new `Op`, no new `Input`.** Photographs, examinations and locks are tables of the pack; everything the screens show is read from them and
   from what the player has done. A pack without them keeps every byte.
5. **What a lock closes is closed for everybody who asks**: the page, the list, the count, the search and the robot read one directory
   (`PhoneContents`). A screen never decides for itself what may be seen.
6. **The sheet of a picture says and never judges.** Five lines in the same order, the whole date on each, an unknown one said quietly. That two of
   them do not fit together is for the player to see.
7. **What one looks at is evidence, what one could change is not there.** On somebody else's phone nothing is sent, liked, deleted or watched.

## Consequences

An option that also stands for "time is over" (`onTimeout`) ends its question however it is given, by the clock or by the player's own hand.
A question at a lock has to be asked again until it is answered (`resolve = "retry"`); the compiler refuses anything else.
A look that no longer exists after a mend of the script is dropped, and the minutes come back with it.

## Reversal

Remove the tables `photos`, `exam` and `lock`, the app `photos`, the tool `unlock` and `Examination`. Old packs and saves do not name them.
