# Reader view

Keep P31.02, P31.05 and P31.07 beside this directory. Run
`bash check.sh LIB CORE VIEWER` with the compiler directory and serialization core jar listed in P31.02.
VIEWER is the unmodified P21.11 `apps/files/src/main/kotlin/studio/apps/files/doc/DocViewer.kt` from
5318a2bce38e7d2a08aaed51390d89613e977155, blob 2088acf75ad0cc177da18f1c61bbea2caffc74ce.
The JVM test uses that viewer to check the original two-page line address.

Use one ReaderView per open document and one bound Page per shown page. The same immutable document supplies
the P31.05 layout and P31.07 fallback. Typed pages use empty regions and no decoded image. Each reader row
retains the exact transcript line. Lay out its runs in the kit body role at fontScale, with marginNumber
outside the text. Wrap within the row. Draw a thin divider before the indicated cells. For indentAndMark,
inset the row and draw the localized annotation marker. Copy and mark words from source.words only.

Only open a menu after select succeeds. A rejected selection leaves the prior selection intact.
Keep one active menu. Use original.selected, original.available() and original.perform(action) in both modes.
The live dispatcher owns attempt lifetime, pin storage, word picking and question checks. Dispose the old
binding on close. A thumbnail uses the decoded image key. On openPicture success, keep its page in view.

Isolated JVM projection only. Host rendering, system metrics, real P19.07 hit testing, dispatcher integration,
source verification against the approved Book 2 baseline, and ReaderViewShots for typed and register pages
remain open. No Android, device or screen-reader evidence.
