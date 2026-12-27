# Tareekh · Chapter 2 · Teen Niyam

These are the production assets and portable artwork for the V3 offline web player. **Spoilers ahead.** Play the standalone HTML first.

- **assets/chapter.json** contains the playable script, choice reactions, event IDs and branch conditions. **assets/people.json** and **assets/previous.json** supply the directory and Chapter 1 carry-over.
- **assets/player.html** is the template for the UI, investigation, diary and diagram logic. Open the compiled HTML to play. To build it here, run `python3 build.py`, then `node verify.cjs` for route checks. Python 3.9+ and Node 18+ are sufficient. No network is needed for these two commands.
- **assets/cover.png**, **assets/opening.mp4** and five local fonts are inside the playable HTML. The 30-second opening is a portrait film with music and screen text. **motion/** holds the instrumental track, captions and optional rendering scripts. Rendering the film again requires Node with @napi-rs/canvas, FFmpeg with libx264 and AAC. Run `sh motion/render.sh` from the extracted folder to render a copy.
- **diagrams/** includes ten standalone SVG drawings with local fonts embedded where needed, plus a matching 2× PNG for each. These are exports from the player. The player itself uses the functions in assets/player.html. Editing an exported PNG or SVG alone will not change the game.
- **Decisions.csv**, **Evidence.csv** and **Revision.csv** are editorial reference tables. The script and player are the sources of truth for play.
- **Fonts-OFL.txt** covers the supplied fonts. Keep it with the exports.

## Artwork mapping for integration

| File stem | Player source | Where used |
| --- | --- | --- |
| P2Crate | visual('P2Crate') | Also used for P0107 |
| P2Shot | suitePlate(41, true) | Fixed view in decision 308 |
| P2Mirror-18-03-39, 40, 41, 44, 45 | suitePlate(second) | Five samples in decision 308, with zero-based option indices 2, 3, 0, 1, 4 in display order |
| P0205-option-1, 2, 3 | cropPlate(0), cropPlate(1), cropPlate(2) | Decision 447 in display order. The first drawing is also shown with P0205. |

Keep the written descriptions alongside these diagrams. The in-story recordings and case footage are presented through dialogue, transcripts and illustrated evidence. There are no separate voice-actor recordings or live-action case clips in this edition. This is the web player's source package, without a native Android build.
