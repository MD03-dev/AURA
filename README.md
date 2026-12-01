# AURA Android — v0.1 foundation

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

- Android Gradle Plugin: 9.5.0
- Gradle: 9.6.0
- Kotlin Compose compiler plugin: 2.4.21
- Jetpack Compose BOM: 2026.09.00
- Compile SDK: 36
- Target SDK: 35
- Minimum SDK: 29
- Java toolchain target: 17

AGP 9.5.0 requires Gradle 9.6.0 and JDK 17. See the official [AGP 9.5 release notes](https://developer.android.com/build/releases/agp-9-5-0-release-notes) and [AGP compatibility table](https://developer.android.com/build/releases/about-agp). The Compose compiler plugin version should match the Kotlin version; see the [Compose compiler setup guide](https://developer.android.com/develop/ui/compose/setup-compose-dependencies-and-compiler).

## Quick start

Open this folder in Android Studio (latest stable with AGP 9.5 support), install Android SDK Platform 36 and Build Tools 36.0.0, then run the `app` configuration.

For Termux setup and limitations, read [`docs/TERMUX.md`](docs/TERMUX.md).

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
- The app only permits HTTPS API endpoints.
- Requests are sent to the endpoint configured for the selected provider.
- Do not paste passwords, OTPs, payment credentials or other secrets into chats.
- Do not commit API keys, release keystores, passwords or signing properties to Git.

## Release status

This source package has not yet been built on a physical Android device in this environment. Treat it as source code awaiting the first Android/Termux build and runtime validation. Fix any build or device-specific issues discovered in that validation before calling it a release.

## License

The repository owner should choose and add a license before publishing. Until then, no open-source license is granted by this repository.
