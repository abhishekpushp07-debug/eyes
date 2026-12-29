# Case-building through screen-reader actions

Run `bash check.sh LIB BASE` with JDK 21, Kotlin 2.5.0 compiler libraries, JUnit 4.13.2 and
Hamcrest Core 1.3. JVM 17, warnings as errors. BASE contains P26.08, P26.23, P32.03, P32.04,
P32.06 and P32.08. The sibling drafts supply P32.11, P32.22, P34.01, P34.03, P34.05 and P34.08. If all folders
are together, omit BASE.

For all nine host checks run `bash check.sh LIB BASE WORK SEARCH [DATES]`. WORK holds the sibling
drafts. DATES defaults to WORK/P34.08 and supplies DaySearch and SearchTimeFilter. SEARCH is
the surfaces/src/main/kotlin/studio/surfaces/search folder at technical reference
5318a2bce38e7d2a08aaed51390d89613e977155. Only the Compose Immutable marker is stubbed for the JVM.

Use one ForensicsA11y per attempt with the live preview identity, localized labels and ordinary
announcement callback. Follow its cancel and depart rules, including external tab or focus changes.
Refresh after every change or action, even a refusal. Each page accepts one activation.

- Use the visible LaneAnswer with the resolved answer lane and allowed row and time actions.
  Named statements follow start time, then lane and row order. From and To share the axis's
  pending dot. Both endpoints are selected after To. Rebuild after each axis or spoken edit.
  The host still needs to merge untimed list-only rows using their original positions.
- Use the visible HeardAgainstRead. Give the note and document their own region labels. Only the
  document lines are radio choices. Expose the switch on narrow layouts. Bind playback requests
  to the player. Capture Note.sample from the displayed page for its callbacks on the UI thread.
  Rebind on redraw. Never redirect a late callback to the newest page. A false result leaves
  playback unchanged. Keep the play control on both tabs if audio exists. Without audio, read the
  same transcript. Note.highlighted gives the zero-based indices of the visible sentences
  highlighted at the last playback sample. Refresh after each change. Pass a localized playbackState
  formatter to announce play and pause transitions. The first reading after opening, restoring or
  interrupting a preview is silent, as are requests and subsequent ticks. Use a fresh live preview
  identity on restore even for the same note. Audio controls leave document confirmation intact.
  Switching tabs cancels it.
  Mark playback separately from the document radio selection and leave document focus in place.
- Use the live CaseBoard and names for revealed exhibits. Read numbered slots in order, then tray
  cards. Supply a localized order formatter for both commit and confirmation. Return hands the
  original ticket to the writer. Only its terminal receipt may settle that ticket. Keep Find with
  the mounted board's Finder and refresh after a result, refusal or visibility change.
- In any-year mode create one NotebookDays per visit with the live SearchSurface, SearchTimeFilter
  and its DaySearch. Supply localized headings and the ordinary eligible DayAction handlers.
  Call select on every wheel change, including invalid pairs. Call replace with a reader of the
  currently revealed fields on every visibility change, including while minimized. It publishes
  an empty panel before invoking the reader and reselects the date if visible. A nested replacement
  takes precedence. Call refresh after an action or refusal if still on the same visible preview.
  The spent page clears unless a synchronous refresh has already replaced it.
  On return give the reader a fresh preview identity and call NotebookDays.restore. This restores
  SearchSurface and reselects the last displayed date against the current fields. Discard the
  binding on a slot, branch, mode or locale change. Never replay a previous activation.
  Store the latest NotebookPanel supplied to publish in the UI state. Use its size for
  StudioLazyColumn and capture that exact panel in the item lambda. Read panel[index] there.
  Skip a null item, even if an earlier layout requested it. Render Heading.text with heading
  semantics. If the host supplies speech on focus, call Heading.speak once. Render Result.row
  with its source label, value and existing controls. Keep each row separate even for identical text.
  Use the shared row actions for open, answer and pin. DaySection.action checks the preview and
  routes the original group and row. Keep eligibility and confirmation with the ordinary host.
  Replacing the preview retires the old actions
  even when the same groups remain. Bind only a complete page in display order. Any replacement
  during binding discards the panel.
  Entering search cancels the previous spoken confirmation. It never settles a return or starts Find.

Synthetic JVM semantics only. Production P34.08 UI and notebook wiring, actual mini, Android, TalkBack, both themes,
PhoneSmall 1.3, CaseShots and real device evidence remain open. No adoption before P25.25,
owner GO and the approved P26.01 baseline.
