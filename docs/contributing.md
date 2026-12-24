# Working on Studio

Use Git, JDK 17 and JDK 21, Android SDK platform 37.2 and Build Tools
37.0.0. Set ANDROID_HOME to the SDK directory. Gradle discovers both JDKs.

```sh
git config core.hooksPath .githooks
./gradlew gate
```

Take one pocket at a time on main in ID order. Use a short phase branch
when the work order permits parallel development. Keep the changes isolated.
Use the exact pocket title, for example `P01.20: Commit, branch and large-file hygiene`.
Put the measured result of each check in the body and the ledger.
Ledger commit values are Git subject searches. Pass the value to
`git show` to find the commit without embedding its own hash.

The pre-commit hook lints staged Kotlin, including partially staged edits.
Git supplies the subject to the commit-msg hook, which accepts a pocket ID
or `chore:`. The pre-push hook rejects Git LFS pointers. Store media directly in Git.
Keep the writer's files unchanged and signing materials outside the tree.

The approved public snapshot includes story sources, handoff documents and fixtures.
Review new inputs and all outgoing commits before publishing, including files
added and removed in the same series. The hook checks the tip for pointers only.
Keep credentials, environment files and signing keys outside Git.
See [.studio/README.md](../.studio/README.md) for the restore and publish steps.
