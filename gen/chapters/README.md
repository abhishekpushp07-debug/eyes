# The programs for the chapters

These make the things the owner reads and the test page his ten players play. They only read `chapters/`; none of them changes a chapter. Run every command from the root of this branch.

| Program | What it makes |
|---|---|
| `plan_e01.py` | The 100 numbered lines of the plan of Chapter 1, from one list inside the program. `chapters/e01/plan.md` and the owner's doc "Tareekh: Chapter 1 DNA" hold this text word for word |
| `pdf/build_pdf.py` | The owner's reading copy of a chapter as a web page: every road, every answer and what follows it, in the shape of a phone and in the game's dark look |
| `pdf/build_assets.py` | The asset pages of `chapters/` (title, people, rules, media, hints, carry, check, papers) as one web page in the same look |
| `pdf/topdf.py` | Prints such a page to a PDF with Chrome and gives the file its title |
| `pdf/pdf.css` | The look of both PDFs |
| `play/build.py` and `play/template.html` | The test page for the ten players: one playable road of the chapter, three phones, hints, and the three questions at the end. It holds no plan and no solution. Pictures and films are only named on it |
| `play/test.js` | Plays the test page without a person: the first answer every time, 120 roads by chance, and one that is taken up again in the middle. It reports every error |
| `NOTES.md` | The working notes of the chat that wrote Chapter 1, as they were kept while working. `HANDOFF.md` is the page to trust; the notes only show the way that was taken |

The two checks of a chapter stand beside the chapter itself: `chapters/e01/chapter_check.py` and `chapters/e01/plan_check.py`.

## What is needed once

- Python 3 with `markdown`, `beautifulsoup4`, `playwright` and `pypdf` (`pip install markdown beautifulsoup4 playwright pypdf`)
- Google Chrome at `/usr/bin/google-chrome`, or the browser that `playwright install chromium` brings
- Node with `jsdom` (`npm install jsdom`, in this folder or anywhere above it)
- The app's own reader, for the check of the chapter: `git fetch -q origin main && git show FETCH_HEAD:tools/reference/ref_parse.py > /tmp/ref_parse.py` (the command is the planner's, from `WRITER.md` on the branch `orders`, "Before you call a chapter ready"; look there should the place move)

## After any change to a chapter

```
# 1. the two checks: both must end with FAULTS: 0
python3 chapters/e01/chapter_check.py chapters/e01/e01.txt /tmp/ref_parse.py
python3 chapters/e01/plan_check.py chapters/e01/plan.md

# 2. the owner's reading copy
python3 gen/chapters/pdf/build_pdf.py chapters/e01/e01.txt chapters/e01/open.txt /tmp/ch1.html
python3 gen/chapters/pdf/topdf.py /tmp/ch1.html book/Tareekh_Chapter_1_Hinglish.pdf "Tareekh · Chapter 1 · Hinglish" "Padhne ki copy: saare raaste aur unke nateeje. Test khelne walon ke liye nahi."

# 3. the assets as one PDF
python3 gen/chapters/pdf/build_assets.py /tmp/assets.html
python3 gen/chapters/pdf/topdf.py /tmp/assets.html book/Tareekh_Chapter_1_Assets.pdf "Tareekh · Chapter 1 · Assets" "Coding team ke liye: roop, log, photo, awaaz, video, kaagaz, ishare."

# 4. the test page, and its own test
python3 gen/chapters/play/build.py chapters/e01/e01.txt gen/chapters/play/template.html book/Tareekh_Chapter_1_test.html
node gen/chapters/play/test.js book/Tareekh_Chapter_1_test.html
```

The test of the page must say: reached the three questions `true`, errors `0`, and for the 120 roads: did not reach the end `0`, errors `0`. Its list of "seen" and "not here" looks only at the chat list of the road that takes the first answer every time. Five lines read "not here" there and that is right: four belong to other roads ("Number sahi hai", "Galat number", "Haan beta. Main jaag rahi thi.", "screw naya hai") and the last three words, "Mera kya hoga", stand on the lock screen and not in a chat.

Then send the two PDFs to the owner again under the names he knows ("Tareekh Chapter 1 Hinglish.pdf", "Tareekh Chapter 1 Assets.pdf"), and put the new test page on the page he shares with his players (the artifact "Tareekh · Chapter 1 · test"; `HANDOFF.md` has its address).

## If a line of the plan changes

Change it in the list inside `plan_e01.py`, then:

```
python3 gen/chapters/plan_e01.py /tmp/plan
```

Put `/tmp/plan/plan_body.md` in the place of the 100 lines in `chapters/e01/plan.md` (between the header and "For the writer"), change the same line in the owner's doc, and run `python3 chapters/e01/plan_check.py chapters/e01/plan.md`.

## For Chapter 2 and after

`build_pdf.py`, `topdf.py` and `test.js` take their files as arguments. Three things in these programs still speak of Chapter 1 alone and want a look when the next chapter is written: the list of asset pages at the top of `build_assets.py`, the Hinglish names of the branches in `build_pdf.py` (the table `IF`), and the handful of lines that `play/build.py` moves and `play/test.js` looks for.
