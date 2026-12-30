# ADR-0017 • Consent and reporting

Proposed, pending P26.03, P13.15, P08.23, P42.25 and P44.01. No authorization to collect or deploy.

| Decision | Alternative rejected | Reason |
| --- | --- | --- |
| Only studio hosts for reporting, statistics and configuration | Third-party analytics, ads or crash SDKs | Keep destinations and fields auditable |
| Separate usage and diagnostics, both off, with a permanent minor lock | A single default-on switch | Each purpose requires its own answer |
| Closed event fields and scrubbed crash records | Arbitrary text or full logs | Text can reveal play and story details |
| No player or device tracking ID, with any grouping limited to one day | Stable install ID | Avoid linking play across days |
| Keep raw objects for 30 days and aggregate counts indefinitely | Permanent raw history | Bound exposure and support deletion while raw data exists |
| Accept only signed, validated restrictions | General remote switches | Keep story, price, cadence and consent outside remote control |

A random object reference exists solely to delete that object during retention. It must never identify
a person, be shared across objects or be used to group sessions. P46.20 covers erasure of prior sends.
Withdrawal immediately stops future sharing and clears pending work for that purpose.

P46.07 specifies the app version alone in the User-Agent header for every studio request.
Architecture §4.5 allows only a fixed configuration path without a purpose grant. The statistics
path also requires usage consent under P46.11. Keep both fetches off until the owner resolves
whether the header fits those limits and the gate checks the actual requests under Law 14.
Players can still request deletion after withdrawal.
These are drafts for review alongside the outbound gate, retention tests and store disclosures.
