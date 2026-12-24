# Working on Studio

Use JDK 17 and JDK 21, Android SDK platform 37.2 and Build Tools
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
or `chore:`. Store reviewed binary assets directly in Git. The pre-push hook
checks that the proposed revision contains no Git LFS pointers.
Keep the writer's files unchanged and signing materials outside the tree.
