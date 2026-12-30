# Proposed outbound list for Phase 45

Each adapter send needs one listed kind and its current permission. Refuse every unlisted send.
Check consent again before every retry. Never include a profile reference or display name.
The first two rows follow the J59 draft of P44.01. Add Purchase and its gate together at P45.19.

| Kind | What | Where | When | Why | Consent |
| --- | --- | --- | --- | --- | --- |
| CloudSave | Current save and its progress summary for one title | Player's own saved-games storage | At episode end or on leaving the app, if changed and at least one minute since the last upload | Recover progress on another phone | Signed in to the same profile with explicit cloud-save consent still on |
| AchievementUnlock | Platform ID of an earned achievement | Platform games service for that profile | At the title page or hub, outside the fiction | Record a completed milestone | Player has chosen to sign in to that games profile and remains signed in |
| Purchase | Product ID only | Store billing | One Buy press | Open the store sheet | That Buy press |

The store queries ownership in the store account context and product details by product ID. Those
queries give no permission to buy. Never attach progress, choices, settings or device data to billing.
