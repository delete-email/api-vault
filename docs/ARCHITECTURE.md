# Architecture Overview

This document describes the implemented software architecture, state management, persistence mechanics, and UI rendering pipeline of **API Vault** (`com.apikeyvault.app`).

---

## 1. Architectural Pattern

API Vault follows a single-activity **Unidirectional Data Flow (UDF)** architecture built around Jetpack Compose and AndroidX Lifecycle ViewModel:

```
UI (Jetpack Compose) ──[User Actions]──▶ VaultViewModel ──[Mutations]──▶ VaultRepository
        ▲                                        │                              │
        │                                        ▼                              ▼
StateFlow<VaultUiState> ◀──[combine()]── VaultFilterState            Encrypted Vault File
SharedFlow<VaultEvent>  ──[One-off]───▶ Clipboard / Snackbars         (filesDir/vault.enc)
```

- **UI Layer (`ui/vault/`)**: Stateless-oriented screens and modal sheets (`VaultApp`, `VaultHomeScreen`, `LockScreen`, `AddEditKeySheet`, `KeyDetailSheet`, `SettingsAndBackupSheet`, `VaultOpeningSplash`).
- **State & Event Layer (`VaultViewModel`)**: Combines persistent repository state (`VaultRepository.state`) with ephemeral UI state (`VaultFilterState`: search query, environment filter, revealed IDs, lock state, clipboard countdown, update banner state) into a single `StateFlow<VaultUiState>`. One-off side effects (clipboard copy/clear, snackbar messages, system update notification trigger) flow over a buffered `MutableSharedFlow<VaultEvent>(extraBufferCapacity = 32)`.
- **Data Layer (`VaultRepository` / `EncryptedFileVaultRepository`)**: Serializes `VaultPayload` with `kotlinx.serialization` JSON, encrypts it via `VaultCipher`, and writes atomically under a Kotlin `Mutex`.
- **Cryptographic Layer (`crypto/VaultCrypto.kt`)**: Encapsulates Android Keystore AES-256-GCM encryption (`AndroidKeystoreVaultCipher`), PBKDF2-based backup encryption (`PassphraseCrypto`), PBKDF2 PIN hashing (`PinHasher`), masking, and token helpers.

---

## 2. Persistence and Atomic Writes

All vault entries and user preferences live in a single encrypted file (`vault.enc`) inside `context.filesDir` (app-private internal storage):

1. `VaultRepository.mutatePayload` acquires a `kotlinx.coroutines.sync.Mutex` to serialize concurrent modifications.
2. `VaultPayload` (containing `version`, `entries`, and `settings`) is encoded to UTF-8 JSON (`encodeDefaults = true`, `ignoreUnknownKeys = true`).
3. `AndroidKeystoreVaultCipher.encrypt` encrypts the JSON bytes using AES-256-GCM with a randomized 12-byte IV prepended as `[ivLength (1 byte) | iv (12 bytes) | ciphertext+tag]`.
4. `persist()` writes bytes to `vault.enc.tmp` first, then atomically renames `vault.enc.tmp` to `vault.enc` (with a fallback copy-and-delete if filesystem rename returns `false`).
5. Entries are always sorted with pinned keys first (`isPinned DESC`), then by most recently updated (`updatedAtMillis DESC`).

---

## 3. Lifecycle and Auto-Lock Behavior

- **Cold Start**: `VaultViewModel.init` loads and decrypts `vault.enc`. If `settings.isLockConfigured` is `true` (a Master PIN hash and salt exist), `uiState.isLocked` starts as `true`, hiding all entries behind `LockScreen`. If `biometricEnabled` is also enabled and biometrics/device credentials are available, `VaultApp` invokes `BiometricPrompt` once the opening splash finishes.
- **Background Auto-Lock**: `MainActivity` registers a `LifecycleEventObserver` for `Lifecycle.Event.ON_STOP`. When the activity stops (and `!isChangingConfigurations`), `viewModel.onAppBackgrounded()` locks the vault and clears all `revealedIds` if `settings.isLockConfigured && settings.lockOnBackground` are enabled.
- **Screenshot Blocking**: `VaultApp` observes `uiState.settings.blockScreenshots` and toggles `WindowManager.LayoutParams.FLAG_SECURE` on the activity window.
- **System Launcher Icon Sync**: `ApiVaultApplication` inspects `Configuration.UI_MODE_NIGHT_MASK` in `onCreate()` and `onConfigurationChanged()`, toggling `LauncherLightAlias` and `LauncherDarkAlias` via `PackageManager.setComponentEnabledSetting(..., DONT_KILL_APP)` independently of the in-app `ThemeMode` preference.

---

## 4. Liquid Glass Rendering Pipeline

The UI uses a custom backdrop-capture and RenderEffect pipeline under `ui/theme/` and `ui/theme/backdrop/`:

- **Mesh & Backdrop Recording**: `LiquidGlassMeshCanvas` draws multi-stop radial gradients; `rememberLayerBackdrop()` and `.layerBackdrop(...)` record behind-layer graphics into a `GraphicsLayer`.
- **Hardware-Accelerated Glass (API 31+)**: `Modifier.liquidGlassSurface` uses `drawBackdrop` to apply vibrancy saturation (`colorControls`), Gaussian blur (`blur`), specular directional rim highlights (`Highlight`), and ambient shadows (`Shadow`). On API 33+, interactive cards and pills also apply an AGSL `RuntimeShader` rounded-rectangle lens refraction and chromatic aberration pass (`lens`).
- **Performance Optimization for Full-Height Drawers**: Full-height overlays such as `SettingsAndBackupSheet` explicitly set `enableLens = false` with `blurRadiusDp = 20f` and a `detectVerticalDragGestures` drag-to-dismiss `Animatable` offset so scrolling and closing remain responsive.
- **API 26–30 Fallback**: Devices below Android 12 (`Build.VERSION_CODES.S`) gracefully fall back to translucent gradient fills and bordered shapes without requiring `RenderEffect`.
