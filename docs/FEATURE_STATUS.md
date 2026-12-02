# Feature status — ZUSE AI v0.2.0 (built on AURA v0.1.1)

| Feature | Status | Notes |
|---|---|---|
| Compose chat UI | Implemented in source | Needs Android build/runtime verification |
| Local chat history | Implemented in source | Encrypted with Android Keystore vault |
| Multi-provider settings | Implemented in source | OpenAI-compatible, Gemini, Anthropic |
| API key vault | Implemented in source | AES/GCM + Android Keystore |
| Agent Planner preview | Replaced | Superseded by Workroom pipeline mode |
| Code assistant | Implemented in source | Sends code to selected model; no execution |
| Rust core primitives | Source only | Not linked into APK |
| Streaming responses | Not implemented | Planned |
| Android phone control | Not implemented | Accessibility/permission work required |
| Browser Agent | Not implemented | Planned |
| Multi-Agent runtime (Workroom) | Implemented in source | Debate / Pipeline / Parallel; up to 10 agents, per-agent provider+model+key. Engine unit-tested with fakes; NOT verified against live APIs |
| Image generation | Not implemented | Studio marks this clearly |
| Video Studio: AI storyboard | Implemented in source | JSON storyboard parser unit-tested; live model output not verified |
| Video Studio: lossless trim | Implemented in source | MediaExtractor+MediaMuxer, saves to Movies/ZUSE AI; NOT device-verified, start snaps to keyframe |
| Video generation (cloud API) / re-encode editor | Not implemented | Needs provider adapter / FFmpeg decision |
| Animation system | Implemented in source | Direction-aware tab transitions, press springs, staggered reveals, agent pulse; FULL/REDUCED/OFF setting; not profiled on low-end hardware |
| Voice conversation | Not implemented | Speech adapters pending |
| Code sandbox/terminal | Not implemented | Security isolation required |
| Plugin system/store | Not implemented | Permission and signature model pending |
| Workflow automation | Not implemented | Planned |
| Google Login | Deferred | Explicitly excluded from v0.1 |
| Cloud sync | Not implemented | Local-only v0.1 |
| GitHub Actions CI | Implemented in source | Must run in the connected GitHub repository; not executed in this offline environment |
| Release APK | Not built here | CI is configured to produce a debug artifact; install/runtime and signed release validation remain pending |
