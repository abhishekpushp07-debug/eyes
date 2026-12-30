# Case-building through screen-reader actions

Run `bash check.sh LIB BASE` with JDK 21, Kotlin 2.5.0 compiler libraries, JUnit 4.13.2 and
Hamcrest Core 1.3. JVM 17, warnings as errors. BASE contains P26.08, P26.23, P32.03, P32.04,
P32.06 and P32.08. The sibling drafts supply P32.11, P32.22, P34.01, P34.03, P34.05 and P34.08. If all folders
are together, omit BASE.

For the host checks run `bash check.sh LIB BASE WORK SEARCH [DATES]`. WORK holds the sibling
drafts. DATES defaults to WORK/P34.08 and supplies DaySearch and SearchTimeFilter. SEARCH is
the surfaces/src/main/kotlin/studio/surfaces/search folder at technical reference
5318a2bce38e7d2a08aaed51390d89613e977155. Include the existing coroutines core 1.11.0 in LIB.
The fixture directory is JVM-only. Exclude it
entirely from Android. Its recording stand-ins cover the Compose state cell, one remembered value, lifecycle callbacks,
layout, modifiers, AndroidView, NumberPicker, Studio kit, session frames, FilterChip, SearchResults
and the ordinary four-argument ConversationSearch. Tests execute NotebookSearch, its wheels,
the seven-argument overload, NotebookDayResults,
SearchTimeFilter, both SearchState instances and SearchSurface. They manually run frame effects,
wheel, lazy item, click and disposal callbacks. The fixture runs each effect in runBlocking.
The worker uses the actual coroutine dispatcher. No Compose compiler, accessibility service, automatic
recomposition or visual measurements run in this check.

Append DATES PINNED ENGINE_SEARCH SERIALIZATION after SEARCH to include the producer checks.
PINNED contains kernel and engine/SearchIndex at their repository paths. ENGINE_SEARCH contains
SessionSearch.kt, EarlierMessages.kt and DisplayedText.kt from the same pinned revision.
Use the existing serialization core 1.10.0 and coroutines core 1.11.0. The check applies
producer/SessionSearch.patch only to a temporary copy and compiles engine and surfaces separately.
Exclude both fixture directories from Android. The producer fixture substitutes the session,
file grants, transcript receipt store, items, history source, pack, filePage, infoAt and
sameGroupInfo. EarlierMessages filters synthetic history records. Ordinary queries fail on use.
The renderer receipt checks use the pinned DisplayedText.pin implementation. The engine calls
the existing query functions from ArgumentFiles.kt and RevealedInfo.kt in production.

Use one ForensicsA11y per attempt with the live preview identity, localized labels and ordinary
announcement callback. Follow its cancel and depart rules, including external tab or focus changes.
Refresh after every change or action, even a refusal. Each page accepts one activation.
Capture reader.stagedArrival() after each reading for delayed speech tied to that page. Supply
only revealed messages. A stale callback cannot announce over a different preview. An arrival
leaves the current selection and any confirmation in place.

- Use the visible LaneAnswer with the resolved answer lane and allowed row and time actions.
  Named statements follow start time, then lane and row order. From and To share the axis's
  pending dot. Both endpoints are selected after To. Rebuild after each axis or spoken edit.
  On external replacement use a fresh preview identity and read before enabling axis input.
  A new preview, cancellation or switch to another instrument drops an unfinished interval on
  the next live read. If the new page starts an interval while an old lookup returns,
  the old page cannot clear that start, even when both presses chose the same dot.
  Completed rows and intervals stay selected and need fresh confirmation.
  If two entries share the same record name, formatted time and text, the entire merged
  list uses one-based positions from the localized lineNumber formatter. Send and Confirm
  repeat the selected position or both endpoints in time order. Source names, time labels
  and answer eligibility stay attached to the original entries. Distinct labels need no numbers.
  If a localized position is blank or repeats, the merged list and confirmation use decimal
  positions throughout. Document lines use the same fallback. Cancelling during Confirm
  keeps the selected row, retires the press and requires a fresh Send and Confirm on return.
  When replacing the view, mount the new route on the same reader and question with a fresh
  generation. If Confirm is still checking its preview, the replacement retires that press.
  The new route displays the same selection and takes both presses again.
  The host still needs to merge untimed list-only rows using their original positions.
- Use the visible HeardAgainstRead. Give the note and document their own region labels. Only the
  document lines are radio choices. If any two lines have identical words, each radio starts
  with its one-based document position. Send and Confirm name the same position. Numbering the
  entire document keeps a literal numbered line distinct. Both the document and the merged lanes
  inherit the reader's lineNumber formatter, which defaults to decimal digits. Pass an explicit
  formatter to CaseA11y to override it for both regions. Neither the target identifiers nor
  transcript positions supply these labels.
  Unique lines keep their original wording in a document without repeats.
  Expose the switch on narrow layouts. Bind playback requests
  to the player. Capture Note.sample from the displayed page for its callbacks on the UI thread.
  Rebind on redraw. Never redirect a late callback to the newest page. A false result leaves
  playback unchanged. Keep the play control on both tabs if audio exists. Without audio, read the
  same transcript. Note.highlighted gives the zero-based indices of the visible sentences
  highlighted at the last playback sample. Refresh after each change. Pass a localized playbackState
  formatter to announce play and pause transitions. The first reading after opening, restoring or
  interrupting a preview is silent, as are requests and subsequent ticks. Use a fresh live preview
  identity on restore even for the same note. If the new view starts playback while an old
  preview lookup returns, the next pause is still announced once. Refreshing the same view while
  formatting either playback transition still announces it once. Replacing the view at that point
  starts silently with the same selected line and requires fresh Send and Confirm presses.
  To check a redraw during restore, select the last of three lines with identical first and last
  labels and arm Send. Take a player sample before the next draw. Change the preview identity
  and refresh once inside the first line number lookup. Both Play and Pause must restore silently.
  Repeat with the preview unchanged. Each transition must be spoken once and Confirm must remain armed.
  Audio controls leave document confirmation intact.
  Activating the checked radio again keeps the same line and its confirmation. Choosing another
  line, even one with identical text, requires a new Send and Confirm. A player transition already
  received before that edit is drawn and spoken once on the same preview. A later sample from
  the retired page cannot alter playback. If a touch edit changes the selected line or tab during
  preview lookup, the old sample returns false without advancing the note. Cancelling the reader
  during lookup also rejects the sample. Switching tabs cancels confirmation.
  Mark playback separately from the document radio selection and leave document focus in place.
- Use the live CaseBoard and names for revealed exhibits. Read numbered slots in order, then tray
  cards. If names repeat after trimming and ignoring case, every displayed card gets its own
  localized number, including a card whose name already contains a number. Keep the same CaseA11y
  for the board. Numbers follow the cards from the first ambiguous reading through placement,
  reordering and return to the tray. Slot numbers still describe the current order. Use a
  lineNumber formatter suitable for cards. Blank or repeated numbers fall back to decimal positions.
  Supply a localized order formatter for both commit and confirmation. Return hands the
  original ticket to the writer. Only its terminal receipt may settle that ticket. Keep Find with
  the mounted board's Finder and refresh after a result, refusal or visibility change.
  If the preview lookup moves a card or replaces the inventory, including an equal replacement,
  the old exhibit action is refused. Refresh before opening, placing, moving or returning a card.
- Create one NotebookDays per visit with the same SearchSurface as SearchResults, the live
  SearchTimeFilter and its DaySearch. Supply only the current frame's revealed hits, localized
  headings and ordinary eligible DayAction handlers. Call NotebookSearch with a function creating
  SearchActions whose chips include the supplied current any-year chip, the ordinary text input,
  the visit, a revealed reader, NotebookDateLabels and the host's millisecond clock.
  A fresh press retires both the conversation query and the one-day query before the first wheel
  press. The caller fills ConversationSearch's controls slot with the window button and two
  native NumberPickers. Localize the month and day prompts for null and each complete spoken
  value otherwise. Zero on each picker clears that choice. Other positions map only to
  revealed months or the chosen month's revealed days. Changing month keeps a valid day,
  otherwise clears it and the results. No date is selected on entry. A changed range or label
  creates a new wheel. A month change always replaces the day wheel, even for identical days.
  Restore uses the visit's pair and current choices. Disable platform view state
  saving so previous picker indices cannot select values in a new range.
  Mount rememberPhoneDates(session, title, tokens, locale) once above the notebook and
  renderer within one playback. Supply a stable DateTokens and the current language tag.
  A change of language disposes the old reader, even when both languages share the same forms.
  Rebuild the visit and labels on that change. A non-Compose host must close its PhoneDates
  on replacement. Bind PhoneNotebook to this owner and a localized source label.
  Its engine reader uses ordinary chat and archive eligibility,
  original text before folding, captions, document names and exact renderer transcript receipts.
  It prepends the ordinary earlier-episode projection for non-archive threads. Only earlier
  bubbles from completed episodes participate. PhoneField.shown carries the search field.
  Offer phoneOpen only on eligible rows. Supply the visit's ordinary SearchSurface and
  handlers for the exact earlier HistoryItem and the evidence context and target.
  A refused handler consumes the press. It cannot fall through to a live row with
  the same thread and sequence. Live and archive jumps use the shared SearchSurface.
  Capture PhoneDates.acknowledge(frame) on the UI thread when a renderer publication starts.
  Keep the capture stable across recompositions. Every new capture supersedes outstanding
  callbacks, including draws still waiting for their first acknowledgement. After the renderer
  confirms display, mount DisplayedDateRows once with that capture and the complete,
  append-ordered list of DisplayedRow receipts. Only the displayed strings may contribute.
  Disposal withdraws that publication alone. For a manual host, invoke the capture once
  and call its withdraw on removal or abandonment. Discard a false return. Rebuild on changes
  of frame, file visibility, transcript receipts, playback or language. Never republish stale receipts.
  - Pin takes the exact visible drop, its context and the displayed title and description.
    Both fields can match independently. An ungranted or replaced drop cannot contribute.
  - Paper takes the Files context, original granted directory entry, one-based document
    line and displayed text. The current episode's projected passage must match both the
    line target and its text. Log rows and papers from other episodes remain outside this path.
  - Info takes the rendered VisibleInfo, row id and displayed value. The engine compares the
    full projected page at the revealed prefix and requires that row to be targetable.
  Reject duplicate receipts for one target. For these actions route PhoneField.target,
  never shown.seq. Paper and info posting positions are local to one receipt list.
  The session publication, file grant and receipt identities must still match at paint and activation.
  Recompose on each grant change. Other producers supply NotebookFields with append-ordered
  hits and a validity check for the captured grants.
  A LaunchedEffect reads on entry and frame changes, including while minimized.
  PhoneNotebook observes accepted history replacements. It dispatches history, chat filtering,
  evidence validation, date recognition and sorting to Dispatchers.Default.
  Label formatting, hit expansion, grouping and publication stay on the UI thread.
  A cancelled read or a late return to a replaced panel cannot publish.
  A hidden frame or history clears the projection without reading it. On return even the same
  frame needs a new read. An unbound frame has no accessible wheels or rows.
  Each replacement retires the old panel before the read, discards a superseded result
  and reselects the date if visible. A nested replacement takes precedence.
  Call refresh after an action or refusal if still on the same visible preview.
  The spent page clears unless a synchronous refresh has already replaced it.
  Provide a fresh preview identity on return. The restore control restores navigation and
  reselects the last displayed date against current fields. Discard the binding on a slot,
  branch, mode or locale change. Never replay a previous activation.
  Only the ordinary screen runs the query effect, recent list and count announcement.
  In date mode the overload mounts NotebookDayResults alone below the controls. Observable
  panel state scopes position keys to one publication. Each native year or day-only heading
  stands alone. Do not also call Heading.speak there. Each field has a traversal group with
  separate buttons even when labels and text match. Disposal and stale refusals withdraw
  only the captured panel.
  Rebuild with fresh eligibility on return. Never keep a raw group as a UI callback.
  Use the shared row actions for open, answer and pin. DaySection.action checks the preview and
  routes the original group and row. Keep eligibility and confirmation with the ordinary host.
  Replacing the preview retires the old actions
  even when the same groups remain. Bind only a complete page in display order. Any replacement
  during binding discards the panel.
  If the final visibility check switches the date from 31 December to 1 January,
  the old year heading must stay silent even when the row and preview are unchanged.
  Bind the January page before speaking its year or opening its row.
  To reproduce an interrupted wheel change, start in April with no day selected. Pick 9 April.
  Select 9 November once inside the permission check for the wheel callback, just before
  assigning the date, or just after grouping April. In the last case try both approval and refusal.
  The wheels must show 9 November and the 2025 heading must survive April's delayed disposal.
  Only a fresh press may pin the November row. Repeating the same date inside the initial check
  keeps the newer panel. Disposing it there instead leaves the results silent.
  To reproduce a late Pin, show 9 April and switch to 9 November inside the last permission
  check for the April button. Keep the same frame and preview. Nothing should be pinned.
  Dispose April after rendering November. The November 2025 heading must remain. Return to 9 April.
  The old control stays silent and only a fresh press on the 2019 row may pin it.
  Entering search cancels the previous spoken confirmation. It never settles a return or starts Find.

To reproduce a stale action, display a pin for the same year as a message. Keep a heading,
spoken Open action and wheel callback. Capture the next draw, then dispose the pin before
the next acknowledgement. None of the old callbacks can act. The new draw still publishes.
Switch languages and back with identical date forms. A late callback from the original
reader cannot restore the old pin. Only a new renderer acknowledgement can contribute.

The notebook checks use synthetic JVM calls only. The application still needs to adopt PhoneNotebook, supply localized
labels and ordinary actions, wire actual history storage and evidence navigation, and collect receipts
from the real pin, document and group renderers. A Compose effect alone cannot prove a row
was drawn. Measure replay, incremental and UI costs before
adoption. The JVM recorders
exercise wheel configuration and callbacks only. Native gestures, focus, view reuse, the
actual mini, full Android application build, TalkBack, both themes,
PhoneSmall 1.3, CaseShots and real device evidence remain open. No adoption before P25.25,
owner GO and the approved P26.01 baseline.

## Mounted case navigation

Run `bash android/check.sh LIB HOST G` from this folder with the existing P32.01 offline
Compose and Robolectric host documented in P32.22. G holds all sibling drafts. The runner
compiles the case pages with P32.22's typed mount and shared test fixture. No notebook stand-ins
are on the Android classpath. These synthetic checks use a live ComposeView and the merged
semantics tree. They do not produce CaseShots, drive TalkBack or exercise the mini title.

- Mount CaseBoardScreen with the retained reader, a localized slot formatter and CaseA11y.board
  bound to the same CaseBoard as touch. Read the asker, demand, occupied slots, tray and order.
  A visit to a tray item withdraws the old preview. Remove the screen on interruption, then supply
  a fresh preview on return. Preserve the question and completed order. A retained confirmation
  or spoken arrival from the previous page cannot act on the returned view.
- Keep the original return ticket with the writer through disposal. A pending page has no
  exhibit actions. Never use parent acknowledgement or dismissal as settlement. Advance generation
  after the matching terminal result or an external edit. A refusal restores the previous slots.
  Acceptance returns the exhibit to the tray. Both require fresh confirmation.
- Supply CaseA11y.Lanes.read directly to ForensicsScreen. Mount HearingScreen with CaseA11y.hearing.
  Keep generation stable through ordinary actions. Change it when replacing the layout or
  preview. Only the document radio group chooses a line. Play and pause belong to the note region.
  Use a fresh stagedArrival capture after each reading and send only an actual revealed message.
  Capture the returned note's sample callback at each read. Deliver player samples on the UI
  thread to that exact callback. HearingScreen refreshes on play, pause and visible sentence
  changes, including samples received before the next frame. Ordinary ticks keep the same
  actions. A transition retires old controls and keeps the selected line and live confirmation.
  A replacement generation keeps the selection but requires a fresh Send and Confirm. Delayed
  callbacks from the old page cannot change playback, announce text or submit an answer.
- The mounted checks use both immediate and delayed synthetic samples. They also reinstall
  identical exhibits with a completed order and during a return. Production navigation, player,
  renderer, delivery and writer integration remain open.
