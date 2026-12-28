# ADR-0015 · Identity and cloud saves

Proposed. The studio keeps no accounts. The platform's games profile is the only identity. The app
observes it through the identity port and requests sign-in only on a button press. Without a profile
or platform services, all installed episodes play offline, saves stay local and achievements still count.

Ask once after the player signs in and finishes the first episode. Explain what is copied, where,
why and how to stop or delete it. Give both answers equal weight. Only an explicit yes allows the
app to copy progress to that player's own saved-games storage. There is no second destination.
A sign-in is not cloud-save consent. A decline leaves the game unchanged. Record either answer
and let the player change it in settings. Do not transfer permission between profiles.

Android device backup remains unchanged under the system's own setting. A system restore gives the
game an ordinary local save. Restoring it does not grant permission to upload.

The [outbound list](../book2/outbound.md) limits what adapters can send. The
[account rules](../book2/accounts.md) preserve the single local slot and its atomic writer.
