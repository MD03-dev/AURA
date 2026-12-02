# AURA architecture notes

## Current v0.1 implementation

```text
Jetpack Compose UI
       |
       +-- AuraRepository (local preferences/history)
       |       |
       |       +-- SecureVault (Android Keystore AES/GCM)
       |
       +-- AiGateway
               +-- OpenAI-compatible adapter
               +-- Gemini adapter
               +-- Anthropic adapter

Standalone Rust crate (not linked to APK yet)
       +-- capability routing primitives
       +-- plan validation
       +-- sensitive-action decision policy
```

## Planned architecture

```text
Kotlin + Compose
   |
Android Services / Accessibility / Media / SAF
   |
Rust Core (Planner, Agent Runtime, Memory, Workflow, Policy)
   |
AI Router -> Provider Adapters -> User-configured AI APIs
   |
Tool Engines -> Browser / Phone / Code / Image / Video / Voice
```

The Rust crate is deliberately marked as standalone in this first package. Integrating Rust into Android requires an explicit Android ABI build, JNI/UniFFI boundary, NDK/toolchain setup and device tests. It is not represented as connected until that work is done.

## Provider protocol support

- OpenAI-compatible Chat Completions: OpenAI, xAI, OpenRouter, DeepSeek, Groq, Mistral and custom endpoints that implement the same request/response schema.
- Gemini: `generateContent` REST shape.
- Anthropic: Messages API shape.

This v0.1 adapter does not provide streaming, tool calling, multimodal uploads or provider-specific advanced options. Model IDs and endpoint permissions are controlled by each provider and can change.
