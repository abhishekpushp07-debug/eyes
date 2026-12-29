# What a choice is worth

A finished episode can change the next morning’s group membership, the name on a conversation or the page a player opens. Two rules still apply. **Players cannot return to an earlier episode to play it again. An ending never gives a score.**

## What survives

At the ending lock, save one ordered episode result. The next episode starts from that result. The first starts from the checked initial state.

| Where it lives | What the next episode uses |
| --- | --- |
| Carry | Flags, meter values, pins and their states, player pins, earned cards, counters and committed notebook pages. |
| Season facts beside the carry | Which threads exist, who belongs to each group, the last presence line shown and the name given to a number. Apply only changes revealed on this route, in their original order. An empty group stays empty until someone joins. |
| History rebuilt on demand | Reconstruct conversations and their contents from finished packs and compact replay records when a thread opens. Cache the resulting history for reading. Scrolling back never reopens a decision. |

Patience resets. Open questions and uncommitted drafts stay behind. A reply, removal or discovery on a road the player did not take cannot change tomorrow’s state.

## Who can see what

The player can see yesterday’s last revealed line, their own committed pages and the decisions they made, using the prompts and labels they saw. A timeout uses the interface’s timeout wording. Never expose flag or meter names, meter values, result tags or unchosen options.

Only the writer and builder see the flag ledger, its list of promises and the campaign’s choice shares. Keep these in private build reports. A promise means a flag was set and no written episode has read it yet.

This is the required Book 2 contract. The existing carry resets patience conditionally. Verifying the reset at every episode boundary and persistence of committed pages remains open.

## Check

Follow the JVM instructions in `proposals/book2/A/P35.03/README.md` for the synthetic season facts test. Review the table, exclusions, audience limits and two standing rules separately. The test covers the facts reducer. Save, history, title and interface checks remain open.
