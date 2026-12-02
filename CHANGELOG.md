# Changelog

## 0.2.0 — ZUSE AI
- Rebrand label/icon to ZUSE AI (package id `com.aura.app` kept so upgrades don't break).
- Workroom: multi-AI collaboration (Debate, Pipeline, Parallel), up to 10 agents with own provider/model/role/key.
- Studio: AI storyboard generator with animated timeline, lossless video trim and export to gallery.
- Animation system with FULL/REDUCED/OFF levels and animated tab transitions.
- Removed Agent Planner tab (replaced by Workroom pipeline mode).
- CI: lint now runs after the APK is uploaded.
- Tests: WorkroomEngine, StoryboardParser, AgentJson.


## 0.1.0 — Initial source foundation

- Added Kotlin + Jetpack Compose Android app shell.
- Added local chat UI and encrypted conversation persistence.
- Added provider configuration and encrypted API key storage.
- Added OpenAI-compatible, Gemini and Anthropic request adapters.
- Added Agent Planner preview and Code Lab AI assistant.
- Added standalone Rust core policy/routing primitives.
- Added Termux setup, environment check, debug build and signing helpers.

This is an initial source foundation; see `docs/FEATURE_STATUS.md` for explicit implementation status.

## 0.1.1 — build and security hardening

- Aligned Android Gradle Plugin with the documented Kotlin Compose compiler compatibility range.
- Added verified Gradle bootstrap downloads and GitHub Actions CI.
- Moved Gemini API key authentication to the `x-goog-api-key` request header.
- Hardened endpoint validation, redirect behavior, response size limits and request cancellation.
- Added Kotlin endpoint/provider tests and expanded Rust unit tests.
- Documented why the current pure Kotlin/Java APK is ABI-neutral until native Rust libraries are integrated.
