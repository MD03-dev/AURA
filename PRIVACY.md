# Privacy notes — AURA v0.1

- No AURA account or Google Login is required in v0.1.
- Chat history and provider preferences are stored locally in the app's private storage.
- Chat history and API keys are encrypted using AES/GCM with a key held by Android Keystore.
- When the user sends a prompt, AURA sends the relevant conversation context to the selected provider endpoint. That provider's terms and privacy policy then apply.
- AURA does not include a first-party cloud sync backend in v0.1.
- The app requires Internet permission for AI API calls.
- The app rejects non-HTTPS provider endpoints.

Do not send passwords, OTP codes, payment credentials or other secrets to an AI provider.
