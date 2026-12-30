# Tareekh, Season 1, version 1.1

30 December 2026. 15 chapters, Hinglish and English. **These files give away the whole story, the killer included.**

| Folder or file | What it is |
|---|---|
| `play/` | The finished web game. Open `play/index.html` in Chrome on a computer. |
| `source/` | The story, puzzles, engine, tests, pictures, films and sound it is built from. |
| `shared/` | The same season as plain data for Android: chapters, people, rules, media and recorded test runs. Made by a tool, never edited by hand. |
| `kotlin/` | The story core in Kotlin, with a test that compares it with the web game. No Android screens yet. |
| `KOTLIN-HANDOFF.md` | Start here for Android. |
| `STATUS-173.md` | What happened to each of the 173 suggestions in `../Suggestions-20261230` (on its own branch). |
| `source/assets-wanted/WANTED.csv` | Pictures, films and faces still to be made, with prompts. |

## Change something

- `source/chapters/cNN/story.js`: the chapter in both languages, `['Hinglish','English']`
- `source/chapters/cNN/plus.js`: what version 1.1 adds to that chapter
- `source/chapters/cNN/context.txt`: the lines before each scene
- `source/chapters/cNN/play.js`: puzzles that belong to that chapter only
- `source/engine/README.md`: how the engine works

A new picture goes in under the name in `WANTED.csv`. No story or code changes.

## Build and check

Needs Node only. Run these in `source/`:

```sh
node tools/ctx.cjs            # after a context.txt changed
node tools/check.cjs 1        # the rules of one chapter, 1 to 15
node tools/echoes.cjs         # lines that quote the player
node tools/auto.cjs           # sealed guesses and minutes per part
python3 tools/shrink.py       # lighter pictures, needs Pillow; without it the game is 13 MB bigger
PACK=1 OUT=../play node tools/build.cjs
```

The Kotlin check needs a Kotlin compiler; see the top of `kotlin/check.sh`:

```sh
sh kotlin/check.sh
```

## Not part of the Studio build

This folder is not a Gradle module. Nothing in `titles/`, `engine/` or any other module of the repo was changed. The Kotlin here has not been through `ktlintCheck` or `./gradlew gate`.
