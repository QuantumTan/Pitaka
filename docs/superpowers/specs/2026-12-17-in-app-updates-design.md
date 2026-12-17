# In-App Updates via GitHub Releases — Design

**Date:** 2026-12-17  
**App:** Pitaka (`com.pitaka.app`)

## Intent & Why

Whenever a new version of Pitaka is tagged and pushed to GitHub, every Android phone running an older installed version should automatically show an **"Update available"** pop-up inside Pitaka, download the signed APK right inside the app with a progress bar (without opening a browser or external app), and hand it directly to Android's system update sheet so the app updates in-place while keeping all saved Room data (`pitaka.db`).

## Goals, Non-Goals & Constraints

- **Goals:**
  - **1-step publishing:** Bump version + push a git tag (e.g. `v0.2.0`) → GitHub Actions builds, signs, and publishes the APK to GitHub Releases → installed Pitaka phones automatically detect it.
  - **Stays inside the app:** Pop-up, changelog, and APK download progress all happen inside Pitaka (no Chrome redirect, no Obtainium, no tester login).
  - **Safe in-place updates:** Permanent release signing via gitignored `keystore.properties` so updates install right over the existing app and keep all wallets/transactions intact.
  - **Offline resilience:** If the phone is offline or GitHub is unreachable, Pitaka launches silently with zero errors.
  - **Test safety:** Unit and Robolectric tests run completely offline via a fakeable update-source interface.
- **Non-Goals:**
  - No cloud sync, user accounts, or analytics — financial data stays 100% local in Room.
  - No skipping Android's final OS *"Do you want to update this app?"* confirmation sheet (Android requires user confirmation for any non-Play-Store install, plus a one-time *"Allow from this source"* toggle per phone).
- **Constraints:**
  - `applicationId` (`com.pitaka.app`), `PitakaDatabase` package, and `DATABASE_NAME` (`pitaka.db`) must never change.
  - Phones running an older debug-signed build need one manual reinstall onto the first release-signed build (export JSON backup first, reinstall, restore); every update after that happens in-place automatically.
  - Download URLs must be `https://` only.
  - The configured GitHub releases repository must be **public** (source code can stay in a private repo if desired, with GitHub Actions uploading only the compiled `.apk` to a public releases repo).

## Approaches Considered

1. **GitHub Releases + In-App Downloader (Chosen):** 1-step release flow (push tag → GitHub Actions publishes APK → Pitaka checks GitHub Releases API directly and downloads inside the app). Free, zero manual Firebase Console edits, no user login required.
2. **Firebase Remote Config + APK link:** Requires maintaining Remote Config fields manually in Firebase Console or wiring a Firebase service account into CI.
3. **Firebase App Distribution SDK:** Requires inviting every user's email as a tester and signing in with Google inside Pitaka.

## Architecture & Behavior

### 1. GitHub Releases API Contract
- Configured in `app/build.gradle.kts` via `buildConfigField("String", "UPDATE_GITHUB_REPO", ...)` (defaulting to the user's `owner/repo`, easily changeable in one line).
- Fetches `https://api.github.com/repos/<owner>/<repo>/releases/latest` (with `Accept: application/vnd.github+json` and short connect/read timeouts).
- Parses:
  - `tag_name` (e.g. `v0.2.0` or `0.2.0`) → semantic version compared against `BuildConfig.VERSION_NAME` (supporting `major.minor.patch` numeric comparison).
  - `body` → release notes shown in the pop-up.
  - First `.apk` asset's `browser_download_url` (`https://` verified) + `size` (bytes).
  - Optional: if a `.sha256` text/digest or release checksum is provided later, verifiable; initially validates non-empty APK file downloaded cleanly over HTTPS.

### 2. User Experience (Inside Pitaka)
- **Automatic check on launch:** Runs silently once per app launch in `PitakaApp` (throttled to at most once every 6 hours in release builds; every launch in debug builds). Silent on offline/network errors.
- **"Update available" Pop-up (`AppUpdateDialog`):**
  - Shows `"Update available"`, version badge (`v0.1.0 → v0.2.0`), APK size, and release notes.
  - Buttons: **Update now** and **Later**.
  - Tapping **Later** saves `dismissedUpdateVersion` in `PitakaPreferences` so that specific version won't auto-pop again on launch (still available anytime in Settings).
- **In-App Download & Install:**
  - Tapping **Update now** transitions the same pop-up to a live progress bar (`Downloading… 42% · 5.4 / 12.8 MB`) with a **Cancel** button — user never leaves Pitaka.
  - Streams APK to `cacheDir/updates/pitaka-update.apk` (old cached APKs cleaned up automatically).
  - Once downloaded, checks `packageManager.canRequestPackageInstalls()`:
    - If not yet granted on that phone, shows a 1-tap **"Allow app installs"** step opening Android's *"Install unknown apps → Pitaka"* toggle, then automatically launches the installer when the user returns.
    - Launches Android's system update dialog (`Intent.ACTION_VIEW` with `FileProvider` URI and `application/vnd.android.package-archive`) right over Pitaka so the user taps **Update** and keeps all their data.
- **Settings → App Updates:**
  - New card/row at the bottom of `SettingsScreen` showing current version (`v0.1.0`), update status badge if an update is ready, and a **Check for updates** button that bypasses the 6-hour throttle and opens the pop-up (or shows `"You're on the latest version"`).

### 3. Build, Manifest, Release Signing & GitHub Actions
- Enable `buildConfig = true` in `app/build.gradle.kts` with `UPDATE_GITHUB_REPO`.
- Add `INTERNET`, `ACCESS_NETWORK_STATE`, and `REQUEST_INSTALL_PACKAGES` to `AndroidManifest.xml`, plus a `FileProvider` (`${applicationId}.fileprovider`) backed by `res/xml/update_file_paths.xml`.
- Configure `signingConfigs.release` in `app/build.gradle.kts` reading from gitignored `keystore.properties` (and environment variable fallback for GitHub Actions).
- Add `.github/workflows/release.yml` triggered on `v*` tag pushes: builds the signed release APK (`assembleRelease`), and creates a GitHub Release attaching `pitaka-vX.Y.Z.apk` with auto-generated release notes.

### 4. Layering & Testability
- `domain/model/AppUpdateModels.kt`: Pure Kotlin semantic version parser/comparator (`AppVersion`), `AvailableUpdate`, and `AppUpdateState` sealed hierarchy (`Idle`, `Checking`, `UpToDate`, `Available`, `Downloading`, `ReadyToInstall`, `NeedsInstallPermission`, `Error`).
- `data/update/UpdateReleaseSource.kt` + `GitHubReleaseUpdateSource.kt`: Interface + lightweight `HttpURLConnection` + `kotlinx.serialization` implementation (zero new third-party dependencies needed!).
- `data/update/ApkDownloader.kt` + `ApkInstaller.kt`: Streaming HTTPS downloader with progress/cancellation and `FileProvider` installer helper.
- `data/repository/AppUpdateRepository.kt`: Coordinates throttling, dismissal preference, checking, downloading, and `StateFlow<AppUpdateState>`; wired in `AppContainer` and exposed to `AppViewModel` & `SettingsViewModel`.
- Unit tests cover semantic version comparison (`0.1.0` vs `0.2.0` vs `0.10.0`), GitHub JSON parsing, HTTPS validation, dismissal/throttle rules, and state transitions.
