# Tareekh | Season 1 production handoff

**29 December 2026** · [Repository](https://github.com/abhishekpushp07-debug/eyes) · [Game source at the inspected revision](https://github.com/abhishekpushp07-debug/eyes/tree/60a0c0df9583a4329774f837adf321f899dcffca/Tareekh/Complete-Edition) · [Story workflow](https://github.com/abhishekpushp07-debug/eyes/tree/story/tareekh/.agents/skills)

## Start the new session

1. Paste the entire [editor prompt](EDITOR_PROMPT.txt) in a fresh chat with GitHub and access to the owner's private project. Add the owner's private routing note in that same chat if available. Keep it off public GitHub.
2. Ask the editor to check existing writers, capacity, schedules and source drift before issuing a single new work order. Its own seat is **R01**. The remaining 59 seats are 14 chapter directors, 15 artists, 15 assemblers and 15 QA reviewers.
3. Use the [session sheets](sessions/) to assign work. Open **dashboard.html** from the extracted ZIP for a searchable chapter board. It reads its embedded snapshot offline. Links to GitHub require a connection.
4. Give the editor a tested receipt for each revision. Update a private copy of the trackers. Keep the handoff as an immutable starting point.

This archive contains production directions and a structural inventory. The current picture builds, cast masters, video and owner-specific notes stay in private storage. This handoff neither starts agents nor certifies a finished game.

## What was counted

At game revision **60a0c0df9583a4329774f837adf321f899dcffca**, 15 public chapter JSON files contain **11,899 events**, **594 decision points**, **1,214 option positions** and **98 retry questions**. There are **193 media references across chapter dictionaries, covering 162 distinct keys**. A key can reappear in several chapters. It says nothing about the existence, approval or quality of its art. The numbers below describe the source, with no claim of implementation.

| Session brief | Title | First choice ID | Questions | Retry | Media keys | Roles |
|---|---|---:|---:|---:|---:|---|
| [C01](sessions/C01.md) | Shaadi mein qatl | 14 | 37 | 8 | 32 | R01–R04 |
| [C02](sessions/C02.md) | Teen Niyam | 9 | 38 | 6 | 13 | R05–R08 |
| [C03](sessions/C03.md) | Kinaara | 11 | 47 | 6 | 18 | R09–R12 |
| [C04](sessions/C04.md) | Sawa Nau | 9 | 38 | 5 | 11 | R13–R16 |
| [C05](sessions/C05.md) | Chautha | 14 | 42 | 2 | 16 | R17–R20 |
| [C06](sessions/C06.md) | Saatvin Ghanti | 10 | 46 | 3 | 8 | R21–R24 |
| [C07](sessions/C07.md) | Untees February | 6 | 36 | 7 | 10 | R25–R28 |
| [C08](sessions/C08.md) | Jaal | 10 | 39 | 6 | 9 | R29–R32 |
| [C09](sessions/C09.md) | Doosra Haath | 9 | 35 | 11 | 9 | R33–R36 |
| [C10](sessions/C10.md) | Live | 31 | 36 | 5 | 7 | R37–R40 |
| [C11](sessions/C11.md) | Saatvan Naam | 7 | 39 | 4 | 3 | R41–R44 |
| [C12](sessions/C12.md) | Chhe March | 5 | 37 | 12 | 10 | R45–R48 |
| [C13](sessions/C13.md) | Rahi | 11 | 43 | 12 | 12 | R49–R52 |
| [C14](sessions/C14.md) | Meri Beti | 8 | 42 | 7 | 17 | R53–R56 |
| [C15](sessions/C15.md) | Nau Baje | 5 | 39 | 4 | 18 | R57–R60 |

## Working files

- [Team and recovery](guides/01-operations.md) covers ownership, stuck jobs, hourly review and publication.
- [Picture direction](guides/02-direction.md) covers shot approval, role prompts, bilingual writing and suspense.
- [Player contract](guides/03-engineering.md) covers source provenance, saves, media and integration.
- [Test and acceptance](guides/04-acceptance.md) covers proof, blockers, playtests and final delivery.
- [Local checks](tools/README.md) explains source verification and the receipt checker.
- [60 requested seats](data/roles.csv), [15 chapter queue](data/queue.csv), [choice register](data/choice-register.csv), [media register](data/media-register.csv), [source inventory](data/source-inventory.csv) and [chapter manifest](data/chapters.json) supply editable working copies.
- Copy the files in [templates](templates/) into private work records. Only a checked, redacted progress entry may leave that workspace.

## Boundary between the two branches

The application baseline is gpt28decfinalchapters. Read its applicable repository guidance first. Keep story/tareekh separate. That branch governs story-stage work and has its own rules. Follow applicable local instructions for permitted work. Neither an engineering task nor this handoff authorises a new story stage or publishing private assets. Treat all snapshot risks as items to reproduce.
