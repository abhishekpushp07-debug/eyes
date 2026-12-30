# P46.01 • Privacy and outbound review

From the directory containing both P45.01 and P46.01, run `python3 P46.01/CheckRows.py`.
The header and all three inherited rows must match P45.01 exactly. This keeps the same
profile, save timing and consent conditions in the eight-row successor. Each row needs
six filled cells. Check the consent on each studio row. Usage needs an adult usage grant.
Diagnostics requires consent at the incident and at send time. Deletion requires an explicit
request. The configuration and statistics fetches retain their separate review conditions.

The 98 negative cases cover missing, extra and duplicate rows, all 60 single-cell blanks
including the header and separator, eight consent substitutions, ten missing or widened
version-only User-Agent headers, seven adjacent row swaps and all ten pairwise swaps
of studio consent cells. These checks cover the draft table only. Runtime behavior,
the P44.21 source scan and actual headers and permissions remain unverified.

Compare the two bodyless requests against architecture §4.5 and P46.11 before enabling either.
Both describe a path alone, while the proposed transport also sends the app version.
The proposed review grants no new permission.

Keep P26.03, P13.15, P08.23, P42.25 and P44.01 open. The table is a proposed successor to the
three-row P45.01 draft. Only one owner may apply the approved successor at integration.
Reconcile the actual game-services disclosures and prove each
privacy statement against phase tests before publication. No outbound action is enabled here.
