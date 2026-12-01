# Termux guide (Android ARM64)

## What Termux can do tonight

Termux can download/extract the project, manage source with Git, edit files, run Rust unit tests, create a signing key, and—in a suitable ARM64 environment with a compatible Android SDK/AAPT2—attempt an Android build. Direct Android builds are not guaranteed on every phone: Android SDK tooling and `aapt2` host binaries are a common architecture compatibility issue, and low-RAM devices may be killed by Android while Gradle is compiling.

For the most reliable first APK, use Android Studio on the computer when it is available. Keep the same project; no rewrite is needed.

## 1. Install Termux

Install Termux from its official F-Droid or GitHub distribution, not an obsolete Play Store build. Open Termux and run:

```bash
pkg update -y && pkg upgrade -y
pkg install -y git curl wget unzip zip openjdk-21 android-sdk aapt2 d8 apksigner zipalign rust clang make
```

Then put the extracted project inside Termux home, for example `~/AURA-v0.1`. Do not build from `/sdcard` or shared storage: those paths can be mounted with `noexec` and cause script/Gradle problems.

## 2. Check the environment

```bash
cd ~/AURA-v0.1
bash termux/check-env.sh
uname -m
java -version
./gradlew --version
```

Expected device architecture is `aarch64`. The project includes a small Gradle bootstrap script (`gradlew`) that downloads Gradle 9.6.0 into your private Gradle directory on first run. It avoids needing a preinstalled Gradle package or the binary Gradle wrapper JAR. The project uses Android Gradle Plugin 9.5.0, which requires Gradle 9.6.0 and JDK 17. JDK 21 is normally able to run Gradle 9.6, but the Android build still requires SDK Platform 36 and Build Tools 36.0.0.

## 3. Android SDK requirement

The Termux package `android-sdk` commonly places the SDK at `$PREFIX/opt/android-sdk`. Set the SDK path if needed:

```bash
export ANDROID_HOME="$PREFIX/opt/android-sdk"
export ANDROID_SDK_ROOT="$ANDROID_HOME"
```

The SDK must contain:

```text
$ANDROID_HOME/platforms/android-36
$ANDROID_HOME/build-tools/36.0.0
```

Installing Android command-line tools directly in Termux can be device- and repository-dependent because some Google SDK packages contain Linux host binaries rather than Android/Termux ARM64 binaries. Do not assume that downloading the Linux SDK ZIP guarantees it will run on the phone. If SDK setup becomes troublesome, use Android Studio on the PC or GitHub Actions to build the same source.

## 4. Attempt a debug build

The helper script uses the project Gradle bootstrap and Termux's native `aapt2` override when available:

```bash
cd ~/AURA-v0.1
bash termux/build-debug.sh
```

If successful, the APK is copied to:

```text
dist/AURA-v0.1-debug.apk
```

A debug APK is automatically debug-signed and is suitable for local testing, not for a public release.

## 5. Rust core unit tests

The Rust crate is currently standalone and not linked into the Android APK:

```bash
cd ~/AURA-v0.1/core/rust
cargo test
```

## 6. Create a release signing key (do not do this casually)

A release key must be kept private and backed up. Losing it means future updates cannot be signed with the same identity. Do not upload it to GitHub, chat, cloud drives without encryption, or public storage.

```bash
cd ~/AURA-v0.1
bash termux/create-signing-key.sh
```

The key is created outside the repository at `~/.aura-signing/aura-release.jks`. Keep the alias `aura_release` and the passwords safe. The repository intentionally has no signing passwords in Gradle files.

## 7. Release signing

First produce an unsigned release APK:

```bash
./gradlew :app:assembleRelease --no-daemon
```

Then align and sign it with Termux-native tools:

```bash
bash termux/sign-release.sh
```

This helper uses Termux-native `zipalign` and `apksigner` packages. Do not use host x86 SDK binaries on an ARM64 phone. If signing fails, sign the same unsigned APK using Android Build Tools on the PC. Verify the final APK with `apksigner verify` before distributing it.

## Troubleshooting

- `SDK location not found`: set `ANDROID_HOME` and create `local.properties` with `sdk.dir=/absolute/path/to/Android/Sdk` (do not commit `local.properties`).
- `AAPT2 ... Exec format error`: Gradle downloaded an x86-64 AAPT2. Confirm Termux's ARM64 AAPT2 is installed and the build helper passed `-Pandroid.aapt2FromMavenOverride=$PREFIX/bin/aapt2`.
- Gradle version error: install Gradle 9.6.0; AGP 9.5.0 requires it.
- `OutOfMemoryError` or Termux killed: stop other apps, reduce Gradle workers, or wait and build on the PC. Low-RAM phones may not be able to compile a Compose app reliably.
- Dependency download fails: check the network and rerun the Gradle task; the first build downloads the Android/Compose dependencies.
- APK installs but crashes: capture `adb logcat` on the PC or Android bug report; fix before release.
