# ABI support in v0.1.1

## Why there is one APK today

The Android app currently contains Kotlin/Java and Android framework code only. It does not package native `.so` libraries. The Rust crate under `core/rust` is a standalone `rlib`; it is not linked to the Android app. Therefore the same APK is installable on supported Android devices regardless of whether their CPU ABI is `armeabi-v7a`, `arm64-v8a`, `x86`, or `x86_64`, provided the Android version is API 29 or newer.

The CI job intentionally produces one artifact named `AURA-v0.1.1-universal-debug.apk`. Producing four differently named copies right now would not create four different binaries and would be misleading.

## When ABI-specific APKs become necessary

When Rust or another native component is connected to Android through JNI/UniFFI/NDK and `.so` files are added, build and package a native library for each supported ABI:

- `armeabi-v7a` — 32-bit ARM (the ABI reported by the current RMX3231 device)
- `arm64-v8a` — 64-bit ARM
- `x86` — 32-bit Intel
- `x86_64` — 64-bit Intel

At that point, enable Gradle ABI splits or publish ABI-specific APKs, and verify each package actually contains the matching `lib/<abi>/libaura_core.so`. Do not publish an ABI-labeled APK unless its native payload has been built and checked for that ABI.

## Current device compatibility target

- Android minimum: 10 / API 29
- Current user's reported environment: Android 11, 32-bit `armeabi-v7a` userspace
- No local AI model is bundled; AI calls use user-configured remote API endpoints
