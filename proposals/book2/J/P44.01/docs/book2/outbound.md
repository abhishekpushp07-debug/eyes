# Outbound data

Each adapter send needs one listed kind and its current permission. Refuse every unlisted send.
A profile reference or display name never belongs in either payload.

| Kind | What | Where | When | Why | Consent |
| --- | --- | --- | --- | --- | --- |
| CloudSave | Current save and its progress summary for one title | Player's own saved-games storage | At episode end or on leaving the app, if changed and at least one minute since the last upload | Recover progress on another phone | Signed in to the same profile with explicit cloud-save consent still on |
| AchievementUnlock | Platform ID of an earned achievement | Platform games service for that profile | At the title page or hub, outside the fiction | Record a completed milestone | Player has chosen to sign in to that games profile and remains signed in |
