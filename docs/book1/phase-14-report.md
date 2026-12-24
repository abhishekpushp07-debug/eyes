# Phase 14 · Phone shell checkpoint

**Blocked for title integration.** The phone can display registered content through
slots. The installed app registry, title session, design tokens, view-state codec
and outer phone frame still need to be bound to those slots. No title launch,
release build or integrated navigation result is implied.

## Measured on Android JVM tests

The phone module ran 32 tests across 25 classes with zero failures or skips.
The reducer checked 20 sequences and 10,000 seeded actions. A semantics walk
opened two apps, navigated to a detail, cancelled a back preview, pulsed a
required prompt once and rebuilt the view from its saved route. A separate
test retained a prompt across three sizes. The world hash and journal require
a live session.

| Probe | Observed result | Remaining evidence |
| --- | --- | --- |
| App open and close | Four probes stayed at one composition each over six layer changes | Installed grid and app, spring frame strips |
| Shade | The same four probes stayed at one through six changes | Integrated pull and settle |
| Overlay | The same four probes stayed at one through six changes | Installed surface transitions |
| Status clock | One read over 30 same-minute updates, two after advancing a minute | Director interpolation |
| Badge | One changed badge redrew while the other icon stayed unchanged | Manifest and plugin mapping |
| Ghost keys | One parent composition for 40 key changes | Director playback |
| Theme baselines | Zero approved title goldens | Both home images and the complete screenshot matrix |

The Compose compiler reported a stable host parameter in the fixture plugin.
The module graph covered 22 projects. The genericity guard checked 83 terms.
The phone source has no imports from app plugin implementations.

## Public surface

Seven public types are exposed. The navigation contracts are `PhoneNavigator`
and `PhoneHost`. Surfaces use `SurfaceStyle`, `SurfaceHost`, `SystemPrompt` and
`PromptStyle`. The decorative keyboard uses `GhostKeys`. The parameterized host
keeps route, selector and intent types separate until the session contract lands.
No binary API baselines changed in this phase.

See [the exit blocker](../blockers/P14.25.md) before assessing phase completion.

## P08 integration

Two requests may display the same key when the player retries. The pending
overlay now belongs to one presentation. A delayed tap or the previous
completion cannot remove the replacement. Four surface tests, two typed
mapping checks and the dialog index check passed. Tool, proof, choice and
dismissal inputs reach the acceptance callback. A real session still has
to verify the view version and acknowledge the input.

## P09 integration

The session supplies scene beats, a final readable beat interval and the active focus context. Virtual time covers one tap per beat, restore midway, a repeated location and the return to the same app stack. The registered phone root and approved captures remain open.

## P10 integration

The graph can mount a session host with a fresh stack per playback. Restart retires the old controls, releases title services once and fences late focus reports. The registered app root and view persistence still depend on P13 and P10.11.

## P11 integration

The mounted decision uses the drawn world and rechecks owner identity before delivery. Only the acknowledged request may dismiss its own overlay. Two mounted decisions, six earlier surface cases and three mailbox regression cases passed. Five navigation tests included a predictive back preview that stayed below RESUMED. Final registration, hub transitions and installed device behavior remain open.

The page scope now retires its own overlay on cancellation. The third mounted test confirms that an old callback cannot commit an answer or reopen the page. The two earlier scenarios remain green.

## Additional verification after P12.25

The navigation walk checked focus at 15 points across two synthetic apps, a live shade notice, a required prompt, Back, resize and route reconstruction. A private engine observer confirmed one world digest and zero accepted inputs throughout. Three pointer drags triggered one Home action. A mounted search field stayed above three simulated insets and consumed Back before route navigation. Four mounted child counters held steady across 18 layer updates.

The viewport helper now asserts dimensions after layout. The unfolded, tablet and small configurations passed. All 24 synthetic shell images matched a second mount at the requested size. The shade followed the pointer with its reveal edge while the first 420 pixels of content stayed identical between half and full height. Three additional shade states matched independent remounts. Covered semantics and retired notice actions were checked. Release visual approval, device behavior, installed routes and a disk-backed process restore are still open.
