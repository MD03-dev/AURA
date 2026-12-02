# Source audit and validation report — v0.1.1

Date: 2026-12-01

## Checks completed in the source-editing environment

- Original ZIP integrity: passed (`unzip -t`); the supplied `.sha256` sidecar matched the uploaded source ZIP hash.
- Source tree inventory and manual review: completed for all Kotlin, Rust, Gradle, manifest, documentation and Termux helper files.
- Shell syntax: passed for `gradlew` and all `termux/*.sh` scripts using `bash -n`.
- GitHub Actions workflow: parsed successfully as YAML; Android and Rust jobs were found.
- Kotlin subset check: `AiGateway.kt`, `Models.kt`, and the two unit-test classes compiled with the locally available Kotlin 1.9 compiler against minimal `org.json`/JUnit stubs. This checks Kotlin syntax and the tested pure-JVM logic only; it is not a substitute for compiling against Android/Compose and the pinned Kotlin 2.4.21 toolchain.
- Unit test methods: all 9 endpoint/provider test methods passed in a lightweight local test harness. The harness substitutes JUnit and JSON APIs, so CI must still run the real Gradle/JUnit tests.
- Static security checks: verified Gemini key is sent in `x-goog-api-key`, endpoint validation is called before POST, redirects are disabled, API response reads are capped at 2 MiB, request bodies are capped at 512 KiB, and Stop/Clear invalidate stale chat responses.
- Gradle wrapper execution: attempted, but distribution download was blocked by DNS/network access in this environment (`services.gradle.org` could not be resolved). Therefore the actual Android Gradle build, lint and Android unit-test tasks were not executed here.
- Android SDK build: not executed; this environment has no configured Android SDK (`ANDROID_HOME`/`ANDROID_SDK_ROOT` unset).
- Rust tests: not executed here because `cargo` is not installed in this environment.
- Device install/runtime, provider API calls, Android Keystore behavior and release signing: not tested on physical hardware.

## Changes in this revision

- Aligned AGP to 9.3.1 for the documented Kotlin Compose plugin 2.4.21 compatibility range; kept Gradle 9.6.0.
- Added SHA-256 verification to the custom Gradle bootstrap scripts and wrapper properties.
- Gemini API key now travels in the `x-goog-api-key` header rather than the URL query string.
- Added HTTPS URL validation, blocked embedded URL credentials and fragments, disabled redirects for API POST requests, and bounded response-body reads to 2 MiB.
- Changed request cancellation to track concurrent connections and prevent stale chat results from being appended after Stop/Clear; chat messages are snapshotted on the UI thread before network work is dispatched.
- Added a 512 KiB outbound request limit to reduce memory spikes on low-RAM devices.
- Added provider catalog and endpoint-policy unit tests.
- Added Rust tests for confirmed sensitive actions, reversible actions and oversized plans.
- Added GitHub Actions CI for Android unit tests/lint/debug APK and Rust formatting/tests/Clippy.
- Added ABI documentation: the current source has no native `.so` files, so one APK is correctly ABI-neutral. Per-ABI artifacts are deferred until Rust is linked as native Android code.

## Required validation after pushing to GitHub

1. Confirm the Android CI job passes `:app:testDebugUnitTest`, `:app:lintDebug` and `:app:assembleDebug`.
2. Confirm the Rust job passes formatting, tests and Clippy.
3. Download the debug APK artifact and install it on an Android 11 `armeabi-v7a` device.
4. Open the app, save a test provider key, send a short request, stop a long request, clear chat, and verify persistence after app restart.
5. Test one provider from each distinct adapter family: OpenAI-compatible, Gemini, and Anthropic. Do not test with a production key that has billing privileges unless the user intends to incur charges.
6. Only after successful device tests should a signed release be published.

This report does not claim that an APK has already been built or that device/API tests have passed.
