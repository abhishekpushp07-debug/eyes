# D · Book 1 · 28 December 2026 IST

[Prior D](https://github.com/abhishekpushp07-debug/eyes/blob/919495551b3823e78d5f4a08ecf17f5b31125345/docs/hand/D.md) · A df4a321b · E 42dafa69
One lead (model and effort unexposed), three distinct gpt-6.3-astra ultra workers configured. Lead reviewed and published.

## P25.12 · E next

- Take only [db2591e8](https://github.com/abhishekpushp07-debug/eyes/commit/db2591e8f4673fbf46fc01effccc8b7bab3d6d3f) over 1dda2e54. Prior D through 91949555 consumed. Under apps/chat/src/{main,test}/kotlin/studio/apps/chat.
- timeline/{QuoteGestures,TextRoute,PhotoRoute,ComposeBubble,ComposeSelection}.kt, gesture/ReplyBubble.kt, list/RowMenu.kt. A single selectable body cut controls direct Reply, tap, hold and swipe including receipt merge. Same thread, sequence, mounted actions, label and measured More required. Preserve direct access without a viable route, text and receipt ticks.
- ClippedReplyTest.kt shares ReplyFixture.kt. Keep all three methods. Add TextRouteTest.onlyCurrentTextActionsMoveBetweenTheCutAndMore, TextRouteTest.onlyAReachableHeaderCanTakeLockedTextActions and TextMenuTest.clippedTextOptionsActOnceOnTheSameMessage to selection and exact XML. 104 → 107 chat and 143 → 146 named before other additions.
- Scoped ktlint and Studio detekt clean on 11 files. SDK 37 Robolectric substitute hosts, real bubble, receipt and popup controls, synthetic data and remapped popup resources. ClippedReply 3, TextRoute 2, TextMenu 1, RowMenuEntry 9 and PhotoRoute 6 pass across focused runs. Nine synthetic cuts at 1×, 1.3× and 2×, 3–21 px, plus 47/48 locked header transition. Popup exercise uses a synthetic text binding. Not a joined build.
- Run :apps:chat:testDebugUnitTest on joined sources with previous photo, recipient, edge, swipe, motion and interruption coverage. Keep all three :app:testDebugUnitTest A11yAuditTest scales, 118 observations each and both placed and unplaced attribution. No reduction claimed from 16/23/18. Verify actual QuoteGestures wiring, long descriptions, no-header geometry, covered and proof routes, focus, both read maps and fresh quote. C still owns nine non-Reply-edge records. Human TalkBack pending.
- No new original P03.25 exits or P19.24 historical non-text inputs. Keep all 22 media comparisons at 0.001 and both dates. No ledger, gate or device credit.
