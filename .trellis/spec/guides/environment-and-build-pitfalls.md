# Environment and Build Pitfalls

## WSL Tooling

- Run project commands through `mise exec` so they use the versions and
  environment configured for this repository. `mise exec` applies that
  environment to the child command; it does not modify the calling shell.
- Keep Android builds inside WSL. Do not invoke Windows-side SDKs or tools.
- This repository ignores Markdown files by default (`*.md`). New `.trellis`
  guides therefore do not appear in `git status`; use `git add -f <guide>` when
  the guide is intended to be tracked, and review before committing.

## Android Standard Build

`setup.dart` reads `ANDROID_NDK` directly to locate the NDK compiler. Having an
Android SDK installed is not sufficient if this variable is absent. With the
current mise Android SDK installation, build the ARM64 Standard variant with:

```sh
mise exec -- sh -c 'export ANDROID_NDK=/home/bernie/.local/share/mise/installs/android-sdk/23.0/ndk/28.2.13676358; export PATH="$HOME/.pub-cache/bin:$PATH"; dart setup.dart android --arch arm64 --standard'
```

Update the NDK path if the mise-managed SDK or installed NDK version changes.
The `PATH` prefix is needed because `setup.dart` activates the local
`flutter_distributor` executable under `$HOME/.pub-cache/bin`, which may not
otherwise be visible to the child shell. Without `ANDROID_NDK`, the build fails
while locating `toolchains/llvm/prebuilt`; without the pub-cache path, it stops
with `flutter_distributor: not found` before invoking Flutter's Android build.
For release checks, inspect the APK's `classes.dex` for the accessibility
keep-alive service class; a successful build alone does not prove R8 retained it:

```sh
unzip -p build/app/outputs/flutter-apk/app-arm64-v8a-release.apk classes.dex \
  | strings | rg 'KeepAliveAccessibilityService'
```

The generic form is:

```sh
mise exec -- sh -c 'export ANDROID_NDK=<mise-android-sdk>/ndk/<installed-version>; export PATH="$HOME/.pub-cache/bin:$PATH"; dart setup.dart android --arch arm64 --standard'
```

After builds or tests that resolve Flutter dependencies, check `git status` for
an incidental `pubspec.lock` change before treating it as a source edit. Keep or
revert that change according to the task's dependency-update scope.

## Merge with Existing Local Work

- Before a merge, record both content and index intent for staged, untracked,
  and intent-to-add files. In particular, `git add -N` is an index entry and
  some automatic worktree-save/stash flows fail on it with `Cannot save the
  current worktree state` / `stash failed`.
- If this occurs, do not delete an index lock while a Git process is active and
  do not discard user files. Preserve the worktree and original staging intent,
  temporarily stash the relevant changes, perform the merge, then restore and
  verify the files and their staged/intent-to-add status.
- Keep unrelated task notes and user scripts out of the merge commit; inspect
  `git status`, the staged diff, and recent history before creating it.

## Test Environment Caveats

- A broad Go test run may include machine-sensitive UDP probe tests and
  standard-library JSON escaping assertions. Report exact failing test names;
  run focused tests for the changed subsystem separately instead of treating
  every broad-suite failure as a regression in the change under test.
