# Security Architecture & Threat Model

This document outlines the cryptographic primitives, security controls, assumptions, known limitations, and vulnerability reporting process for **API Vault**.

---

## 1. Cryptographic Primitives

All cryptographic operations use standard `javax.crypto` / `java.security` APIs included in the Android SDK without custom cipher implementations:

| Component | Algorithm / Parameters | Key Origin | Scope |
| :--- | :--- | :--- | :--- |
| **At-Rest Vault Encryption** (`AndroidKeystoreVaultCipher`) | `AES/GCM/NoPadding`, 256-bit key, 128-bit auth tag, randomized 12-byte IV | `AndroidKeyStore` (`api_key_vault_master_key`), `KeyGenParameterSpec` (`PURPOSE_ENCRYPT \| PURPOSE_DECRYPT`, `setRandomizedEncryptionRequired(true)`) | Encrypts `filesDir/vault.enc` |
| **Encrypted Backup** (`PassphraseCrypto`) | `PBKDF2WithHmacSHA256` (120,000 iterations, 16-byte random salt) -> 256-bit AES key -> `AES/GCM/NoPadding` (128-bit tag, 12-byte random IV) | User-supplied passphrase (`CharArray`, zeroed via `clearPassword()` / `fill('\u0000')` after derivation) | Portable `apikeyvault-v1` JSON backup envelope |
| **Master PIN Verification** (`PinHasher`) | `PBKDF2WithHmacSHA256` (60,000 iterations, 16-byte random salt, 256-bit derived hash) | User-supplied PIN (`>= 4` chars) + `SecureRandom` salt | Verified via constant-time `MessageDigest.isEqual` |
| **Randomness** | `java.security.SecureRandom` | OS CSPRNG | Backup salts, GCM IVs, PIN salts |

---

## 2. Implemented Data Protection Controls

- **Zero Cleartext Persistence**: Saved API keys are only written to disk inside AES-256-GCM ciphertext (`vault.enc`). `android:allowBackup="false"` is configured in `AndroidManifest.xml` to opt out of standard Android cloud backup.
- **Masked Display by Default**: Keys on the home list and detail view are masked (`maskApiKey`: shows first 4 and last 4 characters for keys `>= 12` characters, or full `••••••••` masking for shorter keys) until explicitly revealed.
- **Clipboard Hygiene**:
  - On Android 13+ (`Build.VERSION_CODES.TIRAMISU`), copied secrets attach `ClipDescription.EXTRA_IS_SENSITIVE = true` to suppress system clipboard previews.
  - Configurable auto-clear timer (`Off`, `15s`, `30s` default, `60s`) invokes `ClipboardManager.clearPrimaryClip()` (API 28+) or overwrites with empty `ClipData`.
- **Screen Capture Protection**: Enabling **Block screenshots** applies `WindowManager.LayoutParams.FLAG_SECURE` to block screenshots and hide previews in the system Recents switcher.
- **Background Auto-Lock**: When a Master PIN is set and **Auto-lock on background** is enabled (default `true`), `ON_STOP` clears `revealedIds` and locks the UI.

---

## 3. Network Surface & Permissions

API Vault requests only two Android permissions in `AndroidManifest.xml`:

1. `android.permission.INTERNET`: Used exclusively for:
   - Fetching favicon/brand icons from Google's favicon service (`https://www.google.com/s2/favicons?domain=...&sz=128`) or GitHub avatars (`https://github.com/vjxkulhari.png`), cached in `cacheDir/platform_icons/`. API keys themselves are **never** sent in these URLs; domain detection happens locally in `PlatformIconResolver`.
   - Checking `https://api.github.com/repos/vjxkulhari/api-vault/releases/latest` for newer APK releases.
2. `android.permission.POST_NOTIFICATIONS`: Requested at runtime on Android 13+ so GitHub update alerts can be surfaced via `AppUpdateNotifier`.

---

## 4. Security Assumptions & Threat Model

### Protected Against
- **Casual physical access**: Master PIN / Biometric lock prevents reading keys when the app is locked.
- **Backup file theft**: Exported `.json` backups (`apikeyvault-v1`) use PBKDF2-HMAC-SHA256 + AES-256-GCM; confidentiality depends on the strength of the user's export passphrase.
- **Shoulder surfing / clipboard snooping**: Key masking, `FLAG_SECURE` screenshot blocking, `EXTRA_IS_SENSITIVE`, and clipboard auto-clear reduce accidental exposure.
- **File tampering**: AES-GCM 128-bit authentication tags reject corrupted or modified vault/backup ciphertexts on decryption.

### Known Limitations & Out-of-Scope Threats
- **No independent security audit**: This codebase has not undergone an external third-party cryptographic or penetration audit.
- **Compromised / rooted OS**: Rooted devices, malicious accessibility services, or kernel/OS compromises can inspect process memory while the vault is unlocked or intercept clipboard contents before auto-clear runs.
- **No hardware-backed user-authentication binding on Keystore key**: `AndroidKeystoreVaultCipher` does not set `setUserAuthenticationRequired(true)` on the Keystore key itself; lock enforcement is managed at the application UI layer.
- **No PIN brute-force rate limiting / wipe**: Incorrect PIN entries show an inline error without exponential backoff or auto-wipe.
- **Debug APK distribution**: GitHub Releases currently distribute debug-signed APKs (`app-debug.apk`) for convenience; production Google Play or signed distribution requires a dedicated release keystore.
- **Unrecoverable PIN / Passphrase**: Because PIN hashes are salted and one-way and backups use passphrase-derived keys, forgetting a backup passphrase cannot be recovered.

---

## 5. Reporting a Vulnerability

If you discover a security issue in API Vault:

1. **Do not** disclose exploit details in public GitHub Issues.
2. Use GitHub Private Vulnerability Reporting on the repository (`Security` -> `Advisories` -> `New draft security advisory` at `https://github.com/vjxkulhari/api-vault/security/advisories/new`), or contact the maintainer directly via [github.com/vjxkulhari](https://github.com/vjxkulhari).
3. Include affected version (`versionName`), reproduction steps, and potential impact so the issue can be verified and patched promptly.
