# AURA v0.1.1 — The Foundation Release

<p align="center">
  <strong>One Android device. A world of AI possibilities.</strong>
</p>

AURA is an open-source project exploring a new generation of extensible AI Agents for Android.

Our vision is to bring AI assistance, intelligent workflows, multi-provider LLM connectivity, developer tools, and device-level interactions into one modular mobile platform.

Built with Kotlin, Jetpack Compose, and an evolving Rust Core, AURA is designed to grow through community contributions.

## ✨ What's Included

### Android Application
- Native Android application foundation.
- Jetpack Compose user interface.
- Android 10 (API 29) and newer baseline.
- Local conversation data foundation.

### AI Provider Infrastructure
- OpenAI-compatible API integration.
- Provider adapters for Gemini and Anthropic.
- Support for xAI, OpenRouter, DeepSeek, Groq, Mistral, and custom endpoints.
- User-configured API credentials.
- Encrypted API-key storage using Android Keystore.

### Agent Foundation
- Early Agent Planner interface.
- Task planning preview.
- Initial capability-routing and permission primitives in Rust.

### Developer Experience
- Gradle project structure.
- Rust Core starter crate.
- Termux helper scripts.
- Android CI workflow configuration.
- Architecture and feature-status documentation.

## 🧱 Technology Stack

| Component | Technology |
|---|---|
| Language | Kotlin |
| UI | Jetpack Compose |
| Core foundation | Rust |
| Build system | Gradle |
| Platform | Android 10+ |
| Credential storage | Android Keystore |
| AI integration | Remote provider APIs |

## 🚀 Project Roadmap

AURA aims to evolve toward:

- Multi-Agent orchestration.
- Browser Agent and research workflows.
- Accessibility-based Android interaction.
- Image and video creation workflows.
- FFmpeg-powered media processing.
- Code Lab and sandboxed execution.
- Voice interaction.
- Plugin ecosystem.
- Customizable interface and themes.
- Workflow automation.

These are roadmap goals, not claims of features already implemented in this release.

## ⚠️ Development Status

This is an early foundation release.

The current codebase provides the initial Android application, provider infrastructure, encrypted credential storage, an Agent Planner preview, and a standalone Rust Core foundation.

Advanced device control, actual multi-agent execution, media generation, workflow execution, and sandboxed code execution are not yet implemented.

No installable APK is attached to this release. Android builds and physical-device validation remain outstanding.

## 🤝 Join the Project

AURA is looking for developers, Android engineers, Rust developers, AI/LLM enthusiasts, UI/UX designers, testers, and technical writers.

You can help by:

- Exploring the source code.
- Reporting bugs and compatibility issues.
- Proposing architecture improvements.
- Contributing Android or Rust components.
- Improving documentation.
- Testing provider integrations.
- Sharing ideas and opening pull requests.

Start here:
- Read the README.
- Review the architecture documentation.
- Check the feature-status document.
- Open an issue to discuss an idea or report a problem.

## 🔐 Security & Licensing

Never commit API keys, passwords, signing keys, or private credentials.

The project has not yet selected a final open-source license. Check LICENSE_PENDING.md before redistributing or reusing the code.

## ⭐ Support AURA

If this project interests you, consider starring the repository, sharing it with other developers, reporting issues, and contributing improvements.

Every useful contribution helps move AURA closer to its vision.

**Repository:** https://github.com/MD03-dev/AURA

---

*AURA — An extensible AI Agent platform for Android.*
