# Book 1 scope and fallback review

These are intended fallback checks for the integrated app. The episode journey
and renderer coverage must still establish the observed behavior.

| Feature | Expected experience in the current scope | Roadmap phase |
| --- | --- | --- |
| Live call UI | A missed-call event and an in-phone notice | 28 |
| Recording and voiced dialogue | Written events and transcripts | 27, 38 |
| Dedicated SMS app | Messages in the available conversation view | 29 |
| Staged locations | Narration in the current context | 30 |
| Notifications while closed | Notices only inside the game | 39 |
| Accounts and cross-device saves | Local progress on this phone | 44 |
| Purchases | Available local episodes only | 45 |
| Episode downloads | Bundled content only | 43 |
| Analytics | No external reporting | 46 |
| Complete later-episode instrument bindings | Option lists for any unbound question | 26, 32–34 |
| Additional commissioned art and sound | Readable descriptions and quiet fallbacks | 36, 38 |
| Interface translations | Default interface wording | 42 |
| Tablet-specific layouts | A phone frame on a larger canvas | 48 |

Check each observed event and message body against the renderer registry.
Exercise both the registered path and the generic fallback on the final six
packs. Preserve the observed kind counts separately from this planning table.
