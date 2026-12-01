# Feature status — v0.1 source package

| Feature | Status | Notes |
|---|---|---|
| Compose chat UI | Implemented in source | Needs Android build/runtime verification |
| Local chat history | Implemented in source | Encrypted with Android Keystore vault |
| Multi-provider settings | Implemented in source | OpenAI-compatible, Gemini, Anthropic |
| API key vault | Implemented in source | AES/GCM + Android Keystore |
| Agent Planner preview | Implemented in source | Plans only; does not execute actions |
| Code assistant | Implemented in source | Sends code to selected model; no execution |
| Rust core primitives | Source only | Not linked into APK |
| Streaming responses | Not implemented | Planned |
| Android phone control | Not implemented | Accessibility/permission work required |
| Browser Agent | Not implemented | Planned |
| Multi-Agent runtime | Not implemented | Planner preview only |
| Image generation | Not implemented | Studio marks this clearly |
| Video generation/editor | Not implemented | FFmpeg/cloud integration pending |
| Voice conversation | Not implemented | Speech adapters pending |
| Code sandbox/terminal | Not implemented | Security isolation required |
| Plugin system/store | Not implemented | Permission and signature model pending |
| Workflow automation | Not implemented | Planned |
| Google Login | Deferred | Explicitly excluded from v0.1 |
| Cloud sync | Not implemented | Local-only v0.1 |
| GitHub Actions release | Not implemented | Add after first verified build |
| Release APK | Not built here | Must be built and tested on Android toolchain/device |
