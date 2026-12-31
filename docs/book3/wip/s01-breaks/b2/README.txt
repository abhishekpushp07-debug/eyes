Breaker B of S01, 30 December 2026, brought on by worker C the same day, stopped by the CTO's pause.
s01-desk.patch is applied in full, but for its split of RoadsTest: S15 had split it already (RoadDraws.kt), 9 tests before and 9 after.
sw.py              puts 111 breaks as switches into the checkout named in M (BRK=N), all fit the code of today: 1-16 P51.14, 20-34 P51.15,
                   40-61 P51.19, 70-92 P51.20, 100-121 P51.16, 130-143 the desk. Afterwards: git checkout the files, delete kernel/.../Brk.kt.
br.sh              br.sh <checkout> <module> "0 1 2 .." <classes>: runs them two at a time.
results-*.txt      1-34 against BranchMapTest, BranchPageTest, RoadsTest: 19 red. Green there: 1 7 8 9 10 12 13 14 16 32 33 34. The next step for
                   1 to 16 is BranchRoadsTest in :sim, which plays the engine beside the map. 32 to 34 (words on the page) want a test.
NEVER RAN          40-61, 70-92, 100-121, 130-143. A run of 40-61 was stopped by the pause before it wrote a line.
DeskEverywhere     asks the desk for every line of every practice title. Ran on head 7625ae472: OK. Not since.
PenFuzz            throws odd TOML at the pen. Stopped before it printed anything.
page.js, play1/2.js, desk.sh, qdesk.sh   the desk and the page in Chromium. The paths name a scratch folder of that evening. Not run by worker C.

THE HAND (Vm.Hand), read and not begun. RoadSearch and DeskRun ask VmMoves.valid without a hand, so an answer that lies in a shut file is offered.
A plan: DeskRun keeps a hand beside each step (Vm.hand(title, pack, start).after(step)), each node of RoadSearch its own, and AllRoads in the
tests the same. Then two nodes at one place can differ by their hands: RoadAhead must also keep the pins that open an asked file
(FileVisibility.Granted), the conditional lines that open one (AtAnchor, Photo.after, a picture in a chat) and the locks that were answered.
Else the search merges them and says NONE where there is a road. RoadAhead.parts() does not look into SetOf, Grounds, Phrase and Details,
studio.script.model.ir.parts does: a pin inside such a set is forgotten today. DeskBook gets its carry from carryInto, which plays without a hand too.
