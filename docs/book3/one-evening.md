# One evening: new episodes on the phone

For whoever has the episodes and wants to play them tonight. One command asks one question after the other, stops at the first that a person has to answer, and says who.

```sh
tools/book3/episodes-in.sh <title> 10-12 --from <folder of the chapters> --before <compiled title that is out now>
```

| It asks | A no goes to | What to do then |
|---|---|---|
| Are the chapters in the title as they were written? | the writer | `docs/book3/phase-55.md`. A chapter never changes on the way in; the page of the intake says which line is not understood. Every chapter of the range has to lie in the folder; one with other letters than the title has moves in only by `studioc story intake <folder> --into <title> --replace e10` |
| Does the title compile? | whoever binds the episodes | The first error names file and line. `studioc doctor <title>` says more |
| Is everything the episodes ask for bound, or plain text with a reason? | the writer | Bind it, or write a row in `book/needs.toml` with `met = "text"`, `why` and `by`: `docs/bindings/needs.md` |
| Do films, walls and rooms fit, and can the weakest phone answer? | whoever makes the pictures | Each line names the thing, its number, the limit and the cheapest way out |
| Do the saves of the version before go on? | the writer | "Writer must decide" stands at an episode that is out and has changed its story. One that would begin again, or that is gone, stops here too |
| Do 10,000 seasons reach the end, and none is stuck? | whoever binds the episodes | The report names the season and the question. Fewer, `--runs 200`, are for a first look and never a yes |
| Does the real screen end where the engine ends, on every road? | whoever builds that tool | `docs/book3/walk.md`; a picture of every stop lies in `app/build/walk/`. Without a computer that can build the app: `--no-glass` |

The page `build/reports/evening/<title>.md` holds the answers and no word of the story. The exit code is 0 only when all seven were asked: a question that nobody asked stands there
as `not asked`, and the code is 3. The walk knows the first season only, so in a later one its question is not asked.
A yes needs the words with which its tool ends. A tool that dies without a word, or says one thing and ends with another, is a no.
What no machine can ask stands in the pockets of Phase 69 with `[STORY]`: whether the room is the room of the chapter, and whether a film shows the moment.
