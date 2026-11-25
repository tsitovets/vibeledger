# VibeLedger

Offline-first personal finance tracking for Android — no servers, no accounts, no telemetry.

![Platform](https://img.shields.io/badge/Platform-Android%207.0%2B%20(API%2024)-3DDC84?logo=android&logoColor=white)
![Language](https://img.shields.io/badge/Kotlin-2.4.21-7F52FF?logo=kotlin&logoColor=white)
![UI](https://img.shields.io/badge/UI-Jetpack%20Compose%20%2B%20Material%203-4285F4)
![Database](https://img.shields.io/badge/Database-Room%20SQLite-003B57)
![Offline](https://img.shields.io/badge/Mode-100%25%20Offline-0D6E52)

**VibeLedger** is an expense and income tracker built with Kotlin, Jetpack Compose, Material Design 3, and a local Room (SQLite) database. It operates completely offline with no ads, analytics, or external servers — transactions, categories, security settings, and diagnostic logs remain strictly on your device.

Because the app does not declare the `INTERNET` permission, network access is unavailable at the OS level rather than merely unused.

## Contents

- [Screenshots](#screenshots)
- [Features](#features)
- [Tech stack](#tech-stack)
- [Architecture](#architecture)
- [Requirements & build](#requirements--build)
- [Running tests](#running-tests)
- [Privacy & data isolation](#privacy--data-isolation)
- [Known limitations](#known-limitations)

## Screenshots

![VibeLedger — Overview, Expenses, Income, Charts, and Settings Drawer](docs/screenshots/vibeledger_preview.png)

## Features

### Overview & balance summary

- **Balance card** displaying net balance, financial status (**Surplus** / **Deficit** / **Balanced**), and savings rate percentage.
- **Visual income-to-expense ratio bar**, total income/expense cards, and quick-add buttons (`+` / `−`).
- **Period filters** on the home screen: *All time*, *This month*, *This week*, or a *Custom range* via calendar picker.
- **Recent activity** list showing category, amount, timestamp, and full note beneath the entry time.

### Expenses & income tabs

- Independent period selector per tab — **Day**, **Week**, **Month**, **Year**, **Custom range**, or **All time** — with step-by-step navigation (`‹` / `›`).
- Category breakdown with progress bars and tap-to-filter category chips.
- Full transaction history with quick editing, deletion, and snackbar **Undo**.

### Charts & analytics

- **Pie charts** for *Expense breakdown* and *Income sources*, with external callout lines and category labels.
- **Interactive slice selection**: tap a slice, callout label, or legend row to highlight a category and inspect its entry count, percentage share, and total.
- **Cash-flow comparison** (*Income & expenses*) with animated progress bars and net balance for the selected period.

### Transactions & custom categories

- Transaction editor in a `ModalBottomSheet` with expense/income switching, decimal amount validation, date and time pickers, and notes up to **30 characters**.
- **Custom categories** with a choice of **17 icons** and **13 color palettes** for both expenses and income.
- **Category management**: rename any category (custom or built-in). Deleting a category automatically reassigns all linked transactions to the protected **Other** fallback (`exp_other` for expenses, `inc_other` for income) so no record is orphaned.

### Local JSON backup & strict import validation

- Export and import the database as `.json` through Android's Storage Access Framework — no broad storage permissions required.
- Versioned codec (`LedgerBackupCodec`, format v3) preserves transactions, custom categories, hidden built-in categories, and renamed category overrides, showing a summary confirmation dialog before replacing existing data.
- **Hardened import validation**: enforces a **50 MB** UTF-8 file size cap, collection bounds (100,000 transactions, 200 custom categories, 250 overrides, 50 hidden categories), field length truncation, amount range checks, deduplication, and fallback of unknown `categoryKey` values to the protected defaults.

### App lock, Keystore-bound biometrics & screen privacy

- **Password protection** (4 characters minimum) using `PBKDF2WithHmacSHA256` — 65,536 iterations, a random 16-byte salt, and constant-time verification via `MessageDigest.isEqual`.
- **Strong biometric unlock (`BIOMETRIC_STRONG`)** cryptographically bound to an Android Keystore AES-256 key (`setUserAuthenticationRequired(true)` with a `CryptoObject`). Enrolling or removing device biometrics invalidates the key, requiring password re-entry to re-enable biometric unlock.
- **One-minute background grace period** so quick app switching (e.g., to a calculator) does not force a re-unlock, alongside an instant **Lock now** button in the drawer.
- **`FLAG_SECURE`** is applied while password protection is active, blocking screenshots and hiding sensitive balances in the Recents preview.

### Themes, languages & adaptive layout

- **Three light color themes**, switched instantly and persisted across restarts:
  - **Standard** — light emerald palette.
  - **Sky & Orange** — high-contrast sky blue and orange.
  - **Azure Breeze** — light azure and lagoon teal.
- **Bilingual interface (English / Russian)**: **English** (`Locale.US`) is the default, with instant switching to **Russian** (`ru-BY`) from the settings drawer.
- **Adaptive navigation**: bottom `NavigationBar` on phones and side `NavigationRail` at widths of `600.dp` and above, with a compact version badge (`v1.0`) in the drawer header.

### Offline crash & error diagnostics

- Built-in lightweight local diagnostics (`VibeLedgerApplication` + `OfflineErrorLogger`) with zero third-party dependencies and no network access.
- Records uncaught crashes and non-fatal operational errors (such as backup import/export failures or unexpected biometric errors) to a rotating local file capped at **256 KB**.
- **Privacy-preserving by construction**: logs store stack traces, timestamps, app version, and device info only — never amounts, notes, category names, or backup contents.
- Accessible from the **Diagnostics** section in the drawer: view, copy to clipboard, export as `.txt`, or clear.

## Tech stack

| Area | Choice |
| --- | --- |
| Language | Kotlin 2.4.21 |
| UI | Jetpack Compose (BOM 2024.09.00), Material 3, custom Canvas charts, edge-to-edge |
| Architecture | MVVM — `LedgerViewModel`, `StateFlow`, `collectAsStateWithLifecycle`, `LedgerUiState` |
| Persistence | Room 2.7.0 (`vibe_ledger.db`), schema v5 with migrations 1→2→3→4→5, KSP codegen |
| Concurrency | Kotlin Coroutines and Flow |
| Security | `androidx.biometric` 1.1.0 (`BIOMETRIC_STRONG`), Android Keystore (`AES/CBC/PKCS7Padding`, `CryptoObject`), `PBKDF2WithHmacSHA256`, `FLAG_SECURE` |
| Typography | Bundled local `.ttf` fonts — Plus Jakarta Sans, Space Grotesk |
| Testing | JUnit 4, `kotlinx-coroutines-test`, Robolectric 4.16.1 |
| Build | AGP 9.5.2, Gradle 9.6.0 |

## Architecture

A single-activity Compose app built around unidirectional data flow. Room DAOs expose `Flow`s that `TransactionRepository` coordinates; `LedgerViewModel` combines database streams with active period filters and selection state into an immutable `LedgerUiState` collected by the Compose UI. Writes flow back as suspend calls on the repository, and backup restores execute inside a single Room transaction so a failed import cannot leave a partially replaced database.

```text
app/src/
├── main/java/com/vibeledger/
│   ├── MainActivity.kt              # Entry point: locale, lifecycle, FLAG_SECURE, auto-lock
│   ├── VibeLedgerApplication.kt     # Installs the offline crash logger at startup
│   ├── data/                        # Room entities & DAOs, repository, categories, backup codec
│   ├── diagnostics/                 # OfflineErrorLogger — rotating local log, 256 KB cap
│   ├── i18n/                        # AppLanguageManager — persisted EN/RU selection
│   ├── security/                    # AppLockManager (PBKDF2, grace timer), BiometricAuthHelper
│   └── ui/
│       ├── VibeLedgerApp.kt         # Root UI, adaptive navigation, settings drawer
│       ├── LedgerViewModel.kt       # Filtering, breakdowns, CRUD
│       ├── LedgerUiState.kt         # UI state & period filter models
│       ├── Formatters.kt            # Amount, date, period & note formatting
│       ├── screens/                 # Overview, CategorySection, Charts
│       ├── components/              # Charts, cards, dialogs, transaction editor, lock screen
│       └── theme/                   # AppThemeManager, Color, Theme, Type
├── main/res/
│   ├── values/strings.xml           # English strings (default)
│   ├── values-ru/strings.xml        # Russian strings
│   ├── font/                        # Bundled .ttf typefaces
│   └── xml/                         # backup_rules.xml, data_extraction_rules.xml
└── test/java/com/vibeledger/        # 51 unit & Robolectric integration tests
```

## Requirements & build

### Prerequisites

- **Android Studio** supporting AGP 9.5.2 and Kotlin 2.4.
- **JDK 17** or newer to run Gradle (compiled bytecode targets Java 11).
- **Android SDK** with `compileSdk 36.1`, `targetSdk 36`, `minSdk 24`.

### Debug build

Keystores are excluded from version control, so a fresh clone needs a local `debug.keystore` matching the `debugConfig` signing block before building:

```bash
git clone https://github.com/<owner>/vibeledger.git
cd vibeledger

keytool -genkeypair -v -keystore debug.keystore -alias androiddebugkey \
  -storepass android -keypass android \
  -keyalg RSA -keysize 2048 -validity 10000 \
  -dname "CN=Android Debug,O=Android,C=US"

./gradlew assembleDebug
```

The generated APK is placed in `app/build/outputs/apk/debug/`. Copying your existing `~/.android/debug.keystore` to the repository root works as well.

### Release build

The `release` build type expects an upload keystore configured via environment variables:

```bash
export KEYSTORE_PATH=/path/to/my-upload-key.jks   # defaults to <repo root>/my-upload-key.jks
export STORE_PASSWORD=...
export KEY_PASSWORD=...

./gradlew assembleRelease
```

The expected key alias is `upload`. Without these variables, the release build will fail at the signing step.

## Running tests

```bash
# Fast JVM unit tests (formatting, backup limits, categories, crash logger)
./gradlew :app:testDebugUnitTest --tests "com.vibeledger.LedgerLogicTest"

# Full test suite
./gradlew :app:testDebugUnitTest
```

## Privacy & data isolation

- No `INTERNET` permission is declared, preventing all network communication. The only declared permission is `USE_BIOMETRIC`.
- `backup_rules.xml` and `data_extraction_rules.xml` whitelist theme and language preferences only. The Room database (`vibe_ledger.db`), password hash, and diagnostic logs are excluded from Android cloud backups and device-to-device transfers on API 31+.
- Transactions, categories, credentials, and logs remain exclusively inside the app's private internal storage. Backups leave the sandbox only when you explicitly choose a destination in the system file picker.
- `dependenciesInfo` excludes the dependency metadata block from APK builds.
