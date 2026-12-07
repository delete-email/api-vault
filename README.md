# API Vault

A modern, native Android **API Key Manager** built with **Kotlin** and **Jetpack Compose**, styled in an **Apple Liquid Glass** design with **SF Pro Display** typography.

## Features

- **Local Encryption:** Stores API keys offline in an encrypted vault protected by Android Keystore AES-256-GCM.
- **Biometric & PIN Lock:** Optional Master PIN lock, Biometric / Device Credential unlock, and auto-lock when leaving the app.
- **Privacy Controls:** Masked key previews, one-tap reveal/copy, sensitive clipboard tagging with auto-clear timer, and optional screenshot blocking.
- **Adaptive Liquid Glass Theme:**
  - **Dark Mode:** Purple-Black obsidian Liquid Glass with matching Dark adaptive launcher icon.
  - **Light Mode:** Warm Pearl & Dark-Orange Liquid Glass with matching Light adaptive launcher icon.
  - **Auto / Manual Switch:** Follows device theme automatically in `Auto` mode, or switch instantly via the header toggle.
- **Automatic Platform Icons:** Detects platform domains from service names, API key prefixes, or endpoint URLs and caches platform icons locally.
- **Encrypted Backup & Google Drive:** Export password-protected backups directly to Google Drive or local storage, and restore/merge anytime.
- **Compatibility:** Supports Android 8.0+ (`minSdk = 26`, `targetSdk = 36`) including Android 14, 15, 16, and 17.

## Tech Stack

- **Language:** Kotlin 2.3
- **UI:** Jetpack Compose, Material 3, SF Pro Display
- **Security:** Android Keystore (`AES/GCM/NoPadding`), `PBKDF2WithHmacSHA256`, `androidx.biometric`
- **Serialization:** `kotlinx.serialization`

## Build & Test

```bash
./gradlew testDebugUnitTest assembleDebug
```

## Developer

**VJXKULHARI**
- GitHub: [github.com/vjxkulhari](https://github.com/vjxkulhari)
- Instagram: [instagram.com/vjxkulhari](https://www.instagram.com/vjxkulhari)
- LinkedIn: [linkedin.com/in/vjxkulhari](https://www.linkedin.com/in/vjxkulhari/)
- Portfolio: [vjxkulhari.netlify.app](https://vjxkulhari.netlify.app/)
