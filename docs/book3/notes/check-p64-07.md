# P64.07 and P64.08, checked as an attacker (W3)

1. **Fixed: an old chat made the phone ring.** A call event under `@ ARCHIVE` was read as "now": ring, call screen, sound, an entry in the call log. The compiler refused such a chat in the middle of a call. Now it is history in `CallReader`, `CallBook`, `CallTrack`, `CallResolver` and `callLog`.
2. **Fixed: a call that ended on one road only.** The next caller hid the mistake, and whoever stayed on the line would never have heard the second phone. The compiler refuses it at the first word of the open call.
3. **Open, for W2 in P64.09: the ring over the end card.** `[inChat, maa.says("Night"), event("incoming")]` ends as `ENDED to Ringing`, and since P64.16 one hears it every three seconds. Expected: `ENDED to Idle`, also after a restore. `enqueueLastRing` in your open work looks like the answer; it needs this test.
4. **For W2 at the merge:** `Item.callEvent()` in P64.09 has to ask `book.isOld(context)` as `reveal` does now, or `isCall`, `isStray` and `lapse` ring for an old chat again. `CallTrackTest.aCallInAnOldChatDoesNotRing` watches it. `speaks` still counts an old ring; that only decides whether a dial gets a screen.
5. **Holds:** a second call into an open one (refused at its line; the engine stays on the first), a caller under his other name (same person; a second heading for one call is refused), a missed call of somebody else during a call.
6. **There is no rewind,** only a restart of the episode, and that builds a new `Playback`: the call begins at `Idle`. A restore into the middle of a call is played after every row by `aRestoreAtEveryStepShowsTheSameCall`.
7. **Read, not played:** two equal lines behind one another, saved right after the answer that follows them. The clock may stand some seconds too far for that one line and is right again with the next.
8. Checks: `CallTrackTest`, `CallLogTest`, `CallResolverTest`, 32 tests, 0 failed. Items 1 and 2 were seen failing before the fix.
