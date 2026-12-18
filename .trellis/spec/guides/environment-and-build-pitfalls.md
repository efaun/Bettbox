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

## Android Release APK and Incremental Builds

For a local Release APK, prefer Flutter's build command over invoking the
Gradle `assembleRelease` task directly. Flutter reads the app version from
`pubspec.yaml`; `android/local.properties` may retain stale
`flutter.versionName` / `flutter.versionCode` values and cause a direct Gradle
build to package an older version. When an exact version is required, pass the
current `pubspec.yaml` values explicitly. For an ARM64 phone, build only the
needed ABI and split APKs:

```sh
BETTBOX_ANDROID_APPLICATION_ID=com.bernie.bettbox mise exec -- flutter build apk \
  --release \
  --target-platform=android-arm64 \
  --split-per-abi \
  --build-name=1.20.5 \
  --build-number=2026121801
```

Replace the example build name and number with the current `pubspec.yaml`
version. The ARM64 split is
`build/app/outputs/flutter-apk/app-arm64-v8a-release.apk`; verify its package,
version, ABI and signing certificate before installing it. Without
`--split-per-abi`, Flutter emits a fat APK containing the selected target
ABIs.

Keep incremental build and dependency caches between builds: do not run
`flutter clean`, `gradlew clean`, or delete `build/` unless a clean rebuild is
specifically needed. Flutter Pub, Gradle, Cargo and CargoKit's generated Dart
runner have separate caches. CargoKit's `.package_hash` marker is in its tool
temporary directory (currently `build/code_forge/build/build_tool/`); it is
derived from the CargoKit `build_tool` source tree and invalidates when that
tree changes. Let CargoKit generate/update the marker itself rather than
creating one manually. A Pub resolution message does not necessarily mean all
packages were downloaded again; the persistent Pub cache is reused when it
contains the locked versions. `CARGO_NET_OFFLINE=true` only disables Cargo
network access; it does not put Dart Pub or Gradle in offline mode.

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
