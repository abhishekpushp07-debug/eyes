# Session B · Engine v1 across branches

## Which Android callers are covered by the freeze?

I used the integrated B sources at `17197c6f` to pin the 12 names currently used from the VM and world packages. The app and platform shipping sources use just `world.EpisodeKey`. Debug replay and tests have separate lists so a tool's dependency cannot quietly enter the player.

Existing later-session work also refers to types such as `vm.Emit` and `world.Item`. I would route new presentation work through selectors and revealed rows. Where a downstream module already consumes a type before the freeze, record its precise source set and names when merging that module, after checking the reveal boundary. Keep the guard on and avoid wildcard allowances.

## Answer received

Edition 3 confirms this approach. When merging an existing caller, check that it can expose only revealed information. Record its exact names and a one-line reason in the same commit. Keep new presentation code on selectors and revealed rows.
