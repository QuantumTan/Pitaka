# Pitaka

**Offline-first personal finance and ledger app for Android, built around everyday Filipino money habits in Philippine Pesos (₱).**

Pitaka keeps your cash, e-wallets (GCash, Maya), bank accounts, savings (*Alkansya*), recurring bills, and personal debts (*Utang*) in one fast, private, local-only ledger. No cloud accounts, no subscriptions, and no ads.

[![Download APK](https://img.shields.io/github/v/release/QuantumTan/Pitaka?label=Latest%20APK&style=flat-square)](https://github.com/QuantumTan/Pitaka/releases/latest)
![Android](https://img.shields.io/badge/Android-8.0%2B%20(API%2026)-1E52E8?style=flat-square)
![Kotlin](https://img.shields.io/badge/Kotlin-2.2-7F52FF?style=flat-square)
![Jetpack Compose](https://img.shields.io/badge/Jetpack%20Compose-Material%203-0B6F3B?style=flat-square)

---

## Why Pitaka?

Instead of generic budgeting dashboards, Pitaka is modeled on familiar Filipino money rituals:

- **Pitaka Passbook & Wallets**: See Everyday liquid money, *Alkansya* savings, and Credit Card liabilities at a glance across Cash, E-wallets, Banks, Credit Cards, and Savings accounts—with per-wallet `Exclude from total` controls and a dedicated Wallet Detail ledger.
- **Printed *Resibo* Slip**: Every logged transaction surfaces a tactile confirmation slip with one-tap Undo.
- ***Kwaderno* Utang Ledger**: Track money owed to you or by you, grouped by person, with partial repayments and stamped **BAYAD** settlements.
- ***Alkansya* Savings Goals**: Allocate real Savings wallet funds toward concrete goals with guardrails so you never over-allocate your balance.

## Features

### Fast Everyday Logging & Focus Home
- **Focus Home**: Uncluttered overview with customizable Home sections (`Upcoming`, `Budgets`, `Alkansya`, `Routine suggestions`) and 4-tab + center `+` navigation (`Home · Ledger · [+] · Plan · Stats`).
- **Quick Add keypad**: Built-in arithmetic expression evaluator (`35+15`, `250-40`) so you can compute totals inline.
- **Offline Taglish/English shorthand parser & `#Labels`**: Type natural entries like `kape 120 gcash #work`, `pamasahe 35+15 #commute`, `sweldo 15k bpi`, or `lunch 180 kahapon cash #boracay` to auto-fill amount, direction, category, wallet, date, and `#labels` with zero internet connection.
- **Templates & Receipt Photos**: Save frequent entries as one-tap templates and attach receipt images stored locally on device.
- **Home Screen Widget**: View your Everyday balance, today's spend, and jump straight into Quick Add in one tap (automatically masks amounts when App Lock is enabled).

### Unified Planning (`Plan`)
- **Planned (Timeline · Bills · Routines)**: Unified schedule combining recurring bills, planned income, daily/weekly routines with quick check-ins, missed-day catch-up, and pattern-based routine suggestions.
- **Flexible Budgets**: Per-category Monthly, Weekly, or *Kinsenas* (1–15 / 16–end) budgets with optional unused-budget Rollover and 1-tap drilldown into filtered Ledger entries.
- **Person-Grouped *Utang***: Record loans and borrowings per person, log partial payments, and stamp settled debts **BAYAD**.
- ***Alkansya* Goals**: Track savings targets backed by actual Savings wallet balances.

### Ledger & Stats
- **Ledger**: Compact monthly flow strip (`In · Out · Net`), *Kinsenas* (`1–15`, `16–end`) period filters, `#Label` filtering, search, wallet/category filters, and inline editing.
- **Stats (`Cashflow · Spending · Balance · Outlook`)**: Multi-month cashflow comparisons, category spending breakdown, Net Worth Balance Trend line chart, wallet balance shares, Credit Card utilization health, and payday outlook forecasts.

### Privacy, Backups & Reminders
- **100% Local Ledger**: All data lives in an on-device SQLite/Room database (`pitaka.db`) using integer centavos (`Long`) for exact peso math.
- **App Security**: Optional Biometric / device PIN App Lock and Hide in Recents protection.
- **Backup & Export**: Full JSON backup and restore with SHA-256 integrity verification, plus CSV export.
- **Local Reminders**: Configurable WorkManager notifications for bills, *utang*, savings deadlines, daily logging nudges, and weekly recaps.
- **In-App Updates**: Checks GitHub Releases directly from Settings, downloads the signed APK, and hands off to Android's package installer.

### Craft & Accessibility
- **Light, Dark & System Themes** with 5 WCAG AA verified palettes (`Cobalt`, `Emerald`, `Clay`, `Indigo`, `Plum`).
- **Typography**: Bricolage Grotesque display type paired with Figtree UI copy and tabular numerals (`tnum`).
- **Accessibility**: Minimum 48dp touch targets, TalkBack semantics on custom visuals, and reduced-motion support.

---

## Install

1. Download the latest signed APK from [GitHub Releases](https://github.com/QuantumTan/Pitaka/releases/latest).
2. Open the downloaded `pitaka-v*.apk` on your Android 8.0+ device and allow installation from your browser/file manager if prompted.
3. Future updates can be installed directly inside the app via **Settings > Check for updates**.

> **Note on network permissions:** Pitaka's ledger, parser, backups, and reminders work completely offline. Internet access is only used when checking or downloading app updates from GitHub Releases.

---

## Tech Stack

| Area | Technology |
|---|---|
| Language & Build | Kotlin 2.2.10, Android Gradle Plugin 9.1.0, Gradle 9.3.1, JVM 17 |
| UI | Jetpack Compose, Material 3, Custom Canvas components |
| Persistence | Room 2.7.0 (`pitaka.db`, schema v8, explicit migrations, exported JSON schemas) |
| Async & Serialization | Kotlin Coroutines & Flow, `kotlinx.serialization` JSON |
| Platform | AndroidX Biometric, WorkManager, Android AppWidget |
| DI | Manual dependency injection via `AppContainer` |
| Testing | JUnit 4, Robolectric, Compose UI Test, Room Testing, `kotlinx-coroutines-test` |

---

## Project Structure

```text
app/src/main/java/com/pitaka/app/
├── data/
│   ├── backup/        # SHA-256 verified JSON backup/restore & CSV export
│   ├── local/         # Room database, entities, DAOs, migrations, mappers, seeder
│   ├── media/         # Local receipt image storage
│   ├── preferences/   # App settings & reminder preferences
│   ├── reminders/     # WorkManager workers & notification helpers
│   ├── repository/    # Focused domain repositories with atomic transactions
│   ├── security/      # Biometric / device credential App Lock helper
│   └── update/        # GitHub Releases updater, APK downloader & installer
├── di/                # AppContainer manual DI & ViewModelProvider.Factory
├── domain/
│   ├── calculator/    # Money formatting, expression evaluator, Taglish parser, forecasts
│   ├── model/         # Pure Kotlin domain models, enums & exceptions
│   └── usecase/       # Cross-repository use cases (Home, History, Insights, Savings, Undo)
└── ui/
    ├── app/           # Root navigation shell, bottom dock, App Lock gate, update dialog
    ├── components/    # Shared tactile components (Resibo slip, Alkansya vessel, charts)
    ├── dues/          # Bills & Utang screen and sheets
    ├── history/       # Transaction ledger, Kinsenas & #Label filters & editing
    ├── home/          # Focus Home overview, wallets deck, customization & routine check-ins
    ├── insights/      # Insights state & ViewModel backing Stats and Budgets
    ├── plan/          # Unified Plan hub (Planned Timeline/Bills/Routines, Budgets, Utang, Alkansya)
    ├── quickadd/      # Fast entry sheet with expression keypad, shorthand parser & #tags
    ├── routines/      # Recurring routine rules, check-ins & suggestions
    ├── savings/       # Alkansya savings goals & allocations
    ├── settings/      # Themes, security, reminders, backups & updates
    ├── stats/         # Dedicated Stats hub (Cashflow, Spending, Balance Trend, Outlook)
    ├── theme/         # Semantic colors, 5 WCAG AA palettes & typography
    ├── wallets/       # Wallet management, Credit Card limits & Wallet Detail ledger
    └── widget/        # Android home-screen Quick Add widget
```

For deeper architectural and design details, see:
- [ARCHITECTURE.md](ARCHITECTURE.md)
- [DESIGN.md](DESIGN.md)
- [PRODUCT.md](PRODUCT.md)

---

## Building from Source

### Prerequisites
- Android Studio (Ladybug or newer) or Android SDK with API 36 installed
- JDK 17+ (CI uses Temurin JDK 21)

### Debug Build

```bash
# macOS / Linux
./gradlew :app:assembleDebug

# Windows (PowerShell)
.\gradlew.bat :app:assembleDebug
```

### Run Unit & Compose UI Tests

```bash
# macOS / Linux
./gradlew :app:testDebugUnitTest

# Windows (PowerShell)
.\gradlew.bat :app:testDebugUnitTest
```

### Signed Release Build

1. Copy [`keystore.properties.example`](keystore.properties.example) to `keystore.properties` (gitignored) and point it to your release keystore, or set `PITAKA_KEYSTORE_PATH`, `PITAKA_KEYSTORE_PASSWORD`, `PITAKA_KEY_ALIAS`, and `PITAKA_KEY_PASSWORD` in your environment.
2. Build the release APK:

```bash
./gradlew :app:assembleRelease
```

The output APK is written to `app/build/outputs/apk/release/app-release.apk`.

If you fork this repository and want the in-app updater to check your own releases, pass:

```bash
./gradlew :app:assembleRelease -Ppitaka.updateGithubRepo=your-user/Pitaka
```

### Automated Releases

Pushing a version tag matching `v*` (for example `v0.2.0`) triggers [`.github/workflows/release.yml`](.github/workflows/release.yml), which builds a signed `pitaka-<tag>.apk` using repository secrets (`PITAKA_KEYSTORE_BASE64`, `PITAKA_KEYSTORE_PASSWORD`, `PITAKA_KEY_ALIAS`, `PITAKA_KEY_PASSWORD`) and publishes a GitHub Release automatically.
