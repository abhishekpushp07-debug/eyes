# Proposed outbound list for Phase 45

Deny every unlisted kind. Check consent at the gate before every send, including retries.
The first two rows reconstruct P44.01. Reconcile them with the accepted list before adoption.
Add the Purchase row and its gate together at P45.19.

| Kind | What | Where | When | Why | Permission |
| --- | --- | --- | --- | --- | --- |
| CloudSave | Save snapshot | Platform saved games | Signed in at a save sync | Restore progress | Cloud save opt-in |
| AchievementUnlock | Earned achievement ID | Platform games | Signed in at hub or title page | Record an achievement | Games sign-in with reporting disclosed |
| Purchase | Product ID only | Store billing | One Buy press | Open the store sheet | That Buy press |

The store queries ownership in the store account context and product details by product ID. Those
queries give no permission to buy. Never attach progress, choices, settings or device data to billing.
