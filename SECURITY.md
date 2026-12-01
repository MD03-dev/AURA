# Security policy

Do not publish API keys, release keystores, passwords, OTPs or private user data in issues or pull requests.

For a suspected security vulnerability, contact the repository owner privately before public disclosure. Include affected version, impact and reproducible steps without sharing real credentials.

AURA v0.1 stores API keys and chat history in an Android Keystore-backed AES/GCM vault. This design still requires testing across app upgrades, backup/restore, device lock changes and OS variants before production use.
