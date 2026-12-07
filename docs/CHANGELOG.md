# Changelog

All notable releases and documented milestones for **API Vault** are recorded here based on repository history and GitHub Releases.

---

## [v1.0.2] - 2026-12-07 (`versionCode = 3`)

### Changed & Added
- Simplified home screen `ApiKeyCard` layout to display only the masked API key, reveal toggle (`Visibility`), and one-tap clipboard copy button; **Edit** and **Delete** remain cleanly inside `KeyDetailSheet` when tapping a card.
- Replaced the random key generator button in `AddEditKeySheet` with a one-tap **Paste from clipboard** (`Icons.Outlined.ContentPaste`) action next to the visibility toggle.
- Added `ApiVaultApplication` with `LauncherLightAlias` and `LauncherDarkAlias` (`Activity` aliases in `AndroidManifest.xml`) so the home-screen/app-grid launcher icon follows the phone's system Dark/Light mode (`UI_MODE_NIGHT_MASK`) independently of the in-app theme toggle.
- Removed the experimental online API key validator (`ApiKeyValidator`) to preserve strict offline-first secret handling (`HttpProbe` retained solely for GitHub release checks).

---

## [v1.0.1] - 2026-12-07 (`versionCode = 2`)

### Changed & Added
- Updated the top edge-to-edge Liquid Glass navbar to dynamically match the active in-app theme (**Dark Purple** gradient in Dark mode, **Dark Orange** gradient in Light mode) with backdrop blur.
- Converted `SettingsAndBackupSheet` into an in-window blurred translucent Liquid Glass drawer with smooth vertical slide transitions and swipe-down-to-dismiss physics.
- Added GitHub Releases update checker (`AppUpdateChecker`) and Android notification helper (`AppUpdateNotifier`) with `POST_NOTIFICATIONS` support.
- Fixed Android 13+ `FragmentActivity` 16-bit `requestCode` `IllegalArgumentException` crash on notification permission request (`ActivityCompat.requestPermissions(..., 1001)`).
- Added explicit day/night adaptive icon backgrounds and mipmap assets (`mipmap-night-anydpi-v26`, `mipmap-night-*`).

---

## [v1.0.0] - Initial Public Release (`versionCode = 1`)

### Added
- Native Android vault built with Kotlin, Jetpack Compose, and Material 3 with custom **SF Pro Display** typography.
- Apple Liquid Glass UI powered by hardware RenderEffect blur and AGSL `RuntimeShader` lens refraction (`backdrop`).
- Local AES-256-GCM encryption via `AndroidKeyStore`, atomic file persistence (`vault.enc`), Master PIN (`PBKDF2WithHmacSHA256`), and `BiometricPrompt` unlock.
- Automatic background locking, screenshot blocking (`FLAG_SECURE`), sensitive clipboard tagging, and configurable clipboard auto-clear countdown.
- Encrypted backup export/import (`apikeyvault-v1`) with Google Drive share integration and merge/replace restore modes.
- Automatic platform domain resolution and icon caching (`PlatformIconResolver` & `PlatformIconCache`).
