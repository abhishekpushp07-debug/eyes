# Read-only checks

With Node 20 or later, from the extracted Tareekh-Handoff folder, point the first command at a local copy of the game source and the second at a completed **private copy** of templates/receipt.json.

~~~sh
node tools/check-source.cjs "/path/to/eyes/Tareekh/Complete-Edition"
node tools/check-receipt.cjs "/private/path/to/receipt.json"
~~~

Neither command installs dependencies or contacts a server. The first compares structural counts and ordered decision, retry and media key lists to the inspected snapshot. It flags missing or duplicate event IDs. A text edit alone may not change those checks. Compare the actual Git revision and review content separately.

The second checks the final chapter receipt for the expected assembler, independent QA, editor, completed fields and absence of open blockers. Use the template without edits as a negative test. It must fail. A passing form cannot verify whether a claimed test occurred. Inspect the evidence before accepting. Keep the blank template intact.

The CSV registers are inventories. Copy them into the private workspace before use. The choice-register prefix id/ protects event IDs on spreadsheet import. Remove only that prefix when comparing with the source. The queue uses mm02 through mm58 for the reference minute of an hourly review. Current scheduler state takes priority.

The dashboard is an offline navigation aid. It never starts a session, contacts an agent or counts live activity.
