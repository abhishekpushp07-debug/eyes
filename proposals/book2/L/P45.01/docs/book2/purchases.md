# Episode passes · proposed behaviour

On the title page, show the episodes available today separately from plans. Display the store's
formatted price unchanged for this session. Without details, hide the price and disable Buy.
Only pressing Buy opens the store sheet. A pending payment grants nothing.

On launch, return to foreground or a store update, refresh ownership outside the story.
Verify each purchase, write its proof atomically, then acknowledge it and publish access.
Retry idempotently after an interruption. Restore uses the same query on a new phone or on request.
Cloud saves carry progress alone. Copying a save cannot open a paid episode.

A failed query leaves local ownership intact. After a confirmed refund, require the pass again
for unstarted episodes and let the current one finish. Keep completed history and saves intact.
An installed episode never waits for a store call. No payment UI appears while the story is open.
