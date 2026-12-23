# ADR-0007 · Scope of the story phone

The phone exposes lock, home, one app at a time, a notification shade, prompts
and a scene layer. The host keeps a single stack for the active app. The
existing JSON decision shares this number and has its own filename.

- No recents view. A second history would compete with Back and saved routes.
- No split screen inside the phone. Two visible apps make read and focus events ambiguous.
- No settings app with pretend switches. A control should change a real behavior.
- No app drawer. Every installed app already has a reachable place on home.
- No home widgets in Book 1. Continuous updates spend frames outside the active story.
- No fictional phone rotation. Resizing the outer frame preserves the intended reading order.

A title that needs one of these features must document the story use, cost,
accessibility impact and regression checks in a separate decision.
