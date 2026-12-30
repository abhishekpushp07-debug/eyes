# Your sharing choices

Draft for review. These choices describe a proposed feature.

You could choose to share usage, diagnostics, both or neither. Both switches would start off.
Sharing usage would require you to say you are at least 18. If you say you are under 18,
both options would stay off and this installation would stop asking.

Usage would tell the studio which episodes you started or finished, roughly how long you played,
which questions needed help, the numbers of the options you chose and which comfort settings
were on. Each batch would include the app and game versions, language and day. It would leave
out the time of day. After an episode, you could see how other players chose where available.

Diagnostics would give the studio clues about failures, including the app build, phone model,
system version, safe mode, episode and the part of the app that failed. Reports would leave
out messages, logs, story text and saves.

The studio would receive these reports directly. The design excludes advertising and outside
analytics or crash services. It would use no lasting player identifier. Grouping could last
at most a day. Each report would have a separate reference for deletion.

Turning a switch off would clear waiting reports for that purpose. You could also ask to delete
reports already sent. Offline requests would wait for a connection. Raw reports would expire
after 30 days. Combined counts could remain indefinitely, including after a deletion request.

Every request to the studio would include your app version. That includes sending reports,
asking to delete them, checking for settings and looking up how others chose. Looking up
choices would tell the studio which episode you finished. It would require usage sharing.

The app could check a fixed address once a day for signed settings that restrict features.
That check would include no information about your play. The two lookups will stay off while
the studio reviews whether they may include the app version.
