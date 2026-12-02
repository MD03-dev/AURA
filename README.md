# AURA Android — v0.1.1 foundation

AURA is planned as a modular Android AI agent. This repository is the first buildable foundation, not a claim that every item in the full product roadmap is already implemented.

## Implemented in this source package

- Native Android app using Kotlin and Jetpack Compose.
- Android 10 (API 29) minimum.
- Chat screen with locally persisted conversation history.
- API provider profiles for OpenAI-compatible APIs, xAI, OpenRouter, DeepSeek, Groq, Mistral, custom OpenAI-compatible endpoints, Gemini and Anthropic.
- API key encryption using AES/GCM with an Android Keystore key.
- Local model/endpoint configuration per provider.
- AI task planner preview using the selected chat model.
- Code assistant that sends code and a request to the selected model.
- Initial Rust core primitives for task capability routing, plan validation and permission decisions (standalone crate; not yet linked into the Android APK).
- Termux helper scripts and signing-key workflow.

## Not implemented yet

The following are roadmap items and must not be treated as working features in v0.1: Accessibility-based phone operation, screen understanding, background automation, actual multi-agent execution, workflow drag-and-drop, plugin installation/runtime, cloud sync, Google Login, image generation, video generation/editing, voice conversation, code execution sandbox, terminal, Git integration, and remote account/device management.

The Studio screen explicitly marks image/video/voice engines as not integrated. Code Lab is an AI coding assistant only; it does not execute code.

## Build configuration

- Android Gradle Plugin: 9.3.1
- Gradle: 9.6.0
- Kotlin Compose compiler plugin: 2.4.21
- Jetpack Compose BOM: 2026.09.00
- Compile SDK: 36
- Target SDK: 35
- Minimum SDK: 29
- Java toolchain target: 17

AGP 9.3.1 requires Gradle 9.5.0 or newer in the 9.x line and JDK 17; this project pins Gradle 9.6.0. See the official [AGP 9.3 release notes](https://developer.android.com/build/releases/agp-9-3-0-release-notes), [AGP compatibility table](https://developer.android.com/build/releases/about-agp), and [Kotlin Gradle compatibility table](https://kotlinlang.org/docs/gradle-configure-project.html). The Compose compiler plugin version should match the Kotlin version; see the [Compose compiler setup guide](https://developer.android.com/develop/ui/compose/setup-compose-dependencies-and-compiler).

## Quick start

Open this folder in Android Studio (Android Studio version compatible with AGP 9.3.1), install Android SDK Platform 36 and Build Tools 36.0.0, then run the `app` configuration.

For Termux setup and limitations, read [`docs/TERMUX.md`](docs/TERMUX.md). ABI packaging details are in [`docs/ABI_SUPPORT.md`](docs/ABI_SUPPORT.md). The source-audit limits are listed in [`docs/VALIDATION_REPORT.md`](docs/VALIDATION_REPORT.md).

## API provider configuration

1. Open AURA → Settings.
2. Choose a provider.
3. Verify and edit the model ID and HTTPS endpoint for your provider account.
4. Paste the API key and choose **Save and use this provider**.
5. Return to Chat and send a test message.

The model IDs in the provider list are examples and may need to be changed to IDs currently enabled on your provider account. API access, quotas and billing are controlled by each provider.

## Security notes

- API keys are encrypted with an AES/GCM key stored in Android Keystore.
- Chat history is encrypted using the same Keystore-backed vault and stored in app-private preferences.
- The app only permits HTTPS API endpoints and does not allow embedded credentials in the URL.
- Gemini API keys are sent in the `x-goog-api-key` header, not in the URL query string.
- Requests are sent to the endpoint configured for the selected provider.
- Do not paste passwords, OTPs, payment credentials or other secrets into chats.
- Do not commit API keys, release keystores, passwords or signing properties to Git.

## Build from GitHub Actions

1. Create a GitHub repository, then upload this project folder (the folder containing `settings.gradle.kts`).
2. Push the `main` branch. GitHub Actions will start the `AURA Android CI` workflow.
3. Open the repository's **Actions** tab, select the successful run, and download the `AURA-v0.1.1-universal-debug` artifact.
4. Extract the artifact and install the debug APK on an Android 10+ device.

For a repository created from Termux, run these commands from the project root after creating the empty repository on GitHub (replace the URL with your own repository URL):

```bash
git init
git add .
git commit -m "Import AURA v0.1.1 source"
git branch -M main
git remote add origin https://github.com/YOUR_ACCOUNT/AURA-Android.git
git push -u origin main
```

## CI build

The GitHub Actions workflow at `.github/workflows/android-ci.yml` runs Android unit tests, lint and debug APK assembly, plus Rust formatting/tests/Clippy. It uploads one `AURA-v0.1.1-universal-debug.apk` artifact. The APK is ABI-neutral today because this Android module has no native `.so` libraries; do not make duplicate ABI-labeled APKs until native libraries are integrated.

## Release status

This source package has not yet been built or installed on a physical Android device in this environment. Treat it as source code awaiting the first Android/Termux build and runtime validation. Fix any build or device-specific issues discovered in that validation before calling it a release.

## License

The repository owner should choose and add a license before publishing. Until then, no open-source license is granted by this repository.

---
## ZUSE AI v0.2.0 (built on AURA v0.1.1)
New: **Workroom** (multi-AI collaboration), **Studio** (AI storyboard + lossless video trim), animated tabs
with a FULL/REDUCED/OFF motion setting. See `docs/FEATURE_STATUS.md` for honest per-feature status.
Not compiled or device-tested at the time of packaging: first CI run is the real check.
