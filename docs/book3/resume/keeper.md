# The keeper of the join (agent 2): where he stands, 31 December 2026, 02:05 UTC

**First line after the waking:** `bash /tmp/claude-0/s/504804402993/scratchpad/r18-on.sh &` in the background, then read `r18.txt` beside it. It does nothing while `r18.sh` still runs, and otherwise goes on from the first step (and the first Android module) that has no result, on the same commit. The last line of `r18.txt` is `DONE` when all is through. The scripts stand in `docs/book3/wip/keeper-tools/` too, in case the folder is gone.

**Landed:** round seventeen, c49890819, joined by the CTO as 0db6601ed (decision 176).

**Round eighteen is a trial:** branch `book3/round18-trial`, commit 112ce77dd, on test since 02:00:28 in `/home/user/keeper`. Nothing of it goes onto `book3/joined` before the CTO has looked.

| In it | Commit |
|---|---|
| S09, S15, S12, S01 | c182496a7, f39b5302c, f5273a629, 358ecd2a4 |
| S14, S04, S05 | d54726e0a, 726c0ab63, 1cbb6ef8b |
| S02 (0be7bda52 first, then its newest) | ef2eb3d08 |
| The builder's last fault of 161 | af3b1fd73 as 91e79dc99 |
| `shards.py` leaves its results where `ledgerCheck` looks, with a test | in the join |

**Steps of the run,** each with a line in `r18.txt` and a log `r18-<step>.log`: guards with all test sources and APK; StrandsTest alone; 20 Android modules whole (`r18-android.txt`, a line for each module and its reds below it); pure whole with titles; the convention module; ktlintCheck; ledgerCheck.

**Red by crew:** nothing known at 02:05; no test of the run had reported yet. What was red before the run and is mended in the trial: checkGenericity in MomentsTest (S09) and in SameCheck, StoryNote, HandOverVoiceTest (S02); OldChatVoicesTest (S01); the order of P57.13 with 7 files (S05); long lines and imports (S02, S15).

**Expected, not a fault of a crew:** `ledgerCheck` names the twelve forms P63.26 to P63.39 "not in pockets.json" until `pockets.py` goes above 25 (the builder, after seventeen). Allowed red by name: ChannelSheetShotsTest in a whole run of `:surfaces` and ReplayerTest's speed limit beside another build, both only if green alone.

**Look twice at** the walks of S02 (ThreePhonesWalkTest, BackTomorrowTest): in SearchHand.kt, HeldPhone.kt, ConversationSearch.kt and LineAndButtonTest.kt the side of the trial stayed, not S02's.

**Then:** name each red test to its crew in one list to the CTO; a hash that breaks something goes back and the round goes on without it, or its small mend is run again alone; merge the newest `book3/joined`, guards once on that very commit, name the head. What came after 02:00 is round nineteen.
