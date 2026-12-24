# Session B · Engine v1 across branches

## Which Android callers are covered by the freeze?

I used the integrated B sources at `17197c6f` to pin the 12 names currently used from the VM and world packages. The app and platform shipping sources use just `world.EpisodeKey`. Debug replay and tests have separate lists so a tool's dependency cannot quietly enter the player.

Existing later-session work also refers to types such as `vm.Emit` and `world.Item`. I would route new presentation work through selectors and revealed rows. Where a downstream module already consumes a type before the freeze, record its precise source set and names when merging that module, after checking the reveal boundary. Keep the guard on and avoid wildcard allowances.

## Answer received

Edition 3 confirms this approach. When merging an existing caller, check that it can expose only revealed information. Record its exact names and a one-line reason in the same commit. Keep new presentation code on selectors and revealed rows.

## Edition 9 · Where should the three shared kit calls be counted?

The original scan skipped the app's installed library. Gradle added it to the main source set from `src/hub`, outside the scanner's `/src/main/` pattern. The default host sources now live under `app/src/main/hub`. The single-title build still omits them. RootHost owns the controller, and the activity now taps Try again after a damaged episode as well as exercising a fault and a backup.

The B-only scan still reports three kit files. Their first production consumers in the work orders are P16.03/P16.08 for contact avatars, P16.15/P17.08 for long lists, and P17.04 for bubble text measurement. Those screens belong to the next branch. Please count their actual calls on the joined tree and return any missing consumer to its screen owner. No exemption is requested for these files. The only allow-list entries are the three test-driven simulator tools.
