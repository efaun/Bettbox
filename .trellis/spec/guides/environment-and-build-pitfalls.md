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

Local Android Release and Debug app builds must always use the Standard
variant; never build or install the non-standard variant locally. Standard
requires both:

- Go core built with `setup.dart --standard` (`with_gvisor`, enabling EasyTier,
  Tailscale, ZeroTier, fake-tcp and gVisor)
- Flutter compiled with `--dart-define=APP_STANDARD=true`

Local device builds target only `arm64-v8a` (`--arch arm64`). `setup.dart` reads
`ANDROID_NDK` directly to locate the NDK compiler. Having an Android SDK
installed is not sufficient if this variable is absent. With the current mise
Android SDK installation, build the ARM64 Standard variant with:

```sh
BETTBOX_ANDROID_APPLICATION_ID=com.bernie.bettbox mise exec -- sh -c 'export ANDROID_NDK=/home/bernie/.local/share/mise/installs/android-sdk/23.0/ndk/28.2.13676358; export PATH="$HOME/.pub-cache/bin:$PATH"; dart setup.dart android --arch arm64 --standard'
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
BETTBOX_ANDROID_APPLICATION_ID=com.bernie.bettbox mise exec -- sh -c 'export ANDROID_NDK=<mise-android-sdk>/ndk/<installed-version>; export PATH="$HOME/.pub-cache/bin:$PATH"; dart setup.dart android --arch arm64 --standard'
```

After builds or tests that resolve Flutter dependencies, check `git status` for
an incidental `pubspec.lock` change before treating it as a source edit. Keep or
revert that change according to the task's dependency-update scope.

## Android Release/Debug APK and Incremental Builds

Local Release and Debug app builds must always use the Standard variant and
build only the `arm64-v8a` ABI. Build the Standard core once before packaging
(`--out core-only` builds `libclash/android/arm64-v8a/libmeta.so` and writes
`libclash/.tags/android-arm64-v8a`), then pass `APP_STANDARD=true` to Flutter so
the Dart feature flags match the Standard core. `dart setup.dart android --arch
arm64 --standard` runs the core build and Flutter packaging together; when
using Flutter's build command directly, use the two steps below and do not invoke
the Gradle `assembleRelease` task directly. Flutter reads the app version from
`pubspec.yaml`; `android/local.properties` may retain stale
`flutter.versionName` / `flutter.versionCode` values and cause a direct Gradle
build to package an older version. `--split-per-abi` is required to keep the APK
arm64-v8a-only; without it Flutter emits a fat APK containing multiple ABIs.

Release (ARM64 Standard):

```sh
mise exec -- dart setup.dart android --arch arm64 --standard --out core-only
BETTBOX_ANDROID_APPLICATION_ID=com.bernie.bettbox mise exec -- flutter build apk \
  --release \
  --split-per-abi \
  --target-platform=android-arm64 \
  --dart-define=APP_STANDARD=true
```

Debug (ARM64 Standard):

```sh
mise exec -- dart setup.dart android --arch arm64 --standard --out core-only
BETTBOX_ANDROID_APPLICATION_ID=com.bernie.bettbox mise exec -- flutter build apk \
  --debug \
  --split-per-abi \
  --target-platform=android-arm64 \
  --dart-define=APP_STANDARD=true
```

The Release APK is
`build/app/outputs/flutter-apk/app-arm64-v8a-release.apk` (Debug:
`app-arm64-v8a-debug.apk`). Verify Standard and ARM64 before installing:
`libclash/.tags/android-arm64-v8a` must be `with_gvisor`; `aapt dump badging`
must report `package: name='com.bernie.bettbox'`, the expected version, and
`native-code: 'arm64-v8a'`; `apksigner verify --print-certs` must match the
device's existing custom-package signing certificate.

### Install only to Android user 0

Install the APK only to the primary Android user (user 0). Do not use a plain
`adb install` or `mobile-mcp` install blindly: this device also has Secure
Folder user 150, and an unscoped install can target or leave the package on the
wrong user. Push the APK and call Package Manager with `--user 0`:

```sh
mise exec -- adb -s <device-serial> push <apk-path> /data/local/tmp/bettbox.apk
mise exec -- adb -s <device-serial> shell pm install -r --user 0 /data/local/tmp/bettbox.apk
mise exec -- adb -s <device-serial> shell rm /data/local/tmp/bettbox.apk
```

After installing, verify `pm path --user 0 com.bernie.bettbox` and that
`dumpsys package com.bernie.bettbox` shows `User 0: ... installed=true` with the
expected `versionCode`; do not uninstall or clear data of other users such as
user 150. `pm install -r --user 0` preserves existing user-0 data only when the
package was already installed for user 0. If the package shows
`installed=false` / `dataDir=null` for user 0, the `-r` install becomes a fresh
empty install — stop and confirm with the user before proceeding.

GitHub Actions Release builds must receive the repository secrets `KEYSTORE`,
`KEY_ALIAS`, `STORE_PASSWORD`, and `KEY_PASSWORD`. The workflow's documented
fallback uses the Gradle debug key when `KEYSTORE` is absent, even though the
artifact is still a Release build; that certificate is not compatible with a
local personal Release keystore. Verify the APK certificate with `apksigner`
before attempting an update, and fail or obtain explicit approval before
uninstalling an incompatible user-0 package.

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
