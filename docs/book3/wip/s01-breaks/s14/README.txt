Breaker A of S01 on S14's writer-1 (P70.06, a27c58ced + de07403a8) and writer-5 (P70.10, 911a2d677). Stopped by the pause, 30 December.
Nothing is mended and no test is added. The code of the checkout is untouched.

Files
  writer5.py, writer1.py    put the breaks into /home/user/s01-a as switches (the first also writes Brk.kt; run it first)
  writer5-own-classes.txt   31 breaks on EveryRoadTest + SittingCheckTest
  writer5-neighbours.txt    those that stayed green there, on 11 neighbour classes. 28, 29, 30, 31 were not run there
  writer1-results.txt       20 breaks (101 to 120) on 7 engine classes, not on the whole module
  Probe*.kt.txt             the scenes, print only, no assertion; raw.sh runs them with their output

Found, each seen in the output of a probe, none mended
  1 P70.10 An old chat (ARCHIVE) whose file opens with a pin of one road: the compiler says nothing, also when the question waits.
    The table refuses the message there (Tender.Gone). The same when no file holds the old chat at all.
    PaperSources.lines and PaperRoads.place look for a spoken line and never ask the file (link "thread") that holds the chat.
  2 P70.10 In a release the warning "The scene is lost there" is an error (heldFor), and `# MEANT: why` above the question is not heard,
    as FairPlay hears it. sittings.md says "leave it if that is the price of what he did": such a title cannot be released.
  3 P70.10 With too many roads the writer reads "Not proven, too many roads: ... The scene is lost there. Give him a right paper", and a
    release stops. FairPlay has STORY_ANSWER_UNCHECKED for this.
  4 P70.10 The advice "Give him a right paper on that road too" leads into "Pin P01 already appears": one pin cannot stand in two branches.
    Better: put the line above the % IF, or give that road a right paper of its own. For grant = "manual": take it away.
  5 P70.06 A message that was changed and then laid down stands on the record without its words: "desk · put to ...".
    Voices.shownMessage finds no row for new words when the target names none.
Read in the code, not run
  6 SittingMoves (sim) counts every file and every old chat as read. With the `hand` of MoveSource it would not. Only tests use it today.
  7 A message kept before its change is refused with "That is not there any more" (seen), though the case table takes it (KeptEveningTest).
    The room offers no way to bring one either (read). For S14 to decide.
