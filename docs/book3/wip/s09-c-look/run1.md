# The first real run of S09's screens, 29 December 2026, tree 69dc21bb1

`:apps:social:testDebugUnitTest` whole: 142 tests ran, 0 failed, and 3 classes did not start (PagesTest, SocialA11yTest at 1.0 and 1.5):
three test processes asked Maven Central for the Android image of Robolectric at once and got 429. Not a red test. They ran afterwards, see below.

`:apps:chat:testDebugUnitTest` whole: 796 tests, 7 failed, the same seven as at 835e05d59, all from S03:
- MediaShotsTest.render: `media-passage-*` (six pictures, the description P61.12 took out) and now also `media-album` and `media-voice` at 1.3.
- ChatLiveShotsTest (flightAnchors, compareBothTallPalettesAndSmallLargeTypeStates, replyCountsWithDisabledAndLongChoices), PatiencePipsShotsTest and
  the two of MediaShotsTest above are one fault: the two call signs stand 1 px further left. `signSpoken` in `thread/ThreadHeader.kt` is a box of 1 dp in
  the row of the header, and pushes them. Difference in every picture only in 276..347 by 14..35, nothing else.
- ChatListA11yTest.headingAndDividerHaveOneAnnouncementEach: the same `signSpoken` is a second live region in the header.
- ChatMotionTest: SIGN_AFTER_MS (240 ms) has no row in `docs/chat-motion.md`.
