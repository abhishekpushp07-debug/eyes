# Book 1 limits and fallbacks

The story and progress stay on this device. The phases below follow the
[roadmap](../roadmap.md). Each row names the experience to check in Book 1.

| Deferred feature | What the player gets now | Phase |
| --- | --- | --- |
| Live call screen and call log | A missed-call line in the conversation and a notice inside the phone | 28 |
| Recorder app and recorded speech | Written events and voice transcripts | 27, 38 |
| Separate SMS app | Messages displayed in the available conversation view | 29 |
| Places as staged scenes | Narration describing the scene | 30 |
| Dedicated email viewer | An event in the conversation | 31 |
| System notifications while closed | In-game notices during play | 39 |
| Accounts and cloud saves | Local progress for each title | 44 |
| Purchases | The installed episodes are available directly | 45 |
| Episode downloads | Episodes bundled with the installation | 43 |
| Analytics | No external activity reporting | 46 |
| Full instrument bindings in Episodes 2–6 | Option lists for unbound questions | 26, 32–34 |
| Additional commissioned art and sound | Descriptions, transcripts and quiet fallbacks | 36, 38 |
| Other interface languages | Default interface wording | 42 |
| Tablet-specific layouts | A phone frame on a larger canvas | 48 |

## Verification

`DeferredFeaturesTest` reads all six compiled episodes, including option
outcomes. It mounts the installed conversation with each distinct kind from
those packs, preserving the event fields and the message body. The inventory
has 29 event kinds, four message body kinds and narration. A separate unknown
kind checks that a supplied text fallback is visible. The missed-call check
requires both a call notice and a visible missed-call line.

For a conversation row, the check removes the labels from a matching control
at the same story time. At least one additional nonempty label must be visible.
Typing stop, presence updates, banner interleaves and ledger transitions affect
other surfaces. Their chat checks require a safe render without a duplicate
line. The test reports the missing kinds together. Its result, the season
journey and the separate platform checks determine which fallbacks work.
The table alone is not proof that they pass.
