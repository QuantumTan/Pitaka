# In-App Updates via GitHub Releases Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Enable Pitaka to automatically check GitHub Releases for newer versions, show an in-app "Update available" pop-up with release notes, download the signed APK right inside Pitaka with live progress, and launch Android's system update sheet in-place, backed by release signing and a GitHub Actions auto-release workflow.

**Architecture:** Clean layered integration matching Pitaka's existing MVVM + manual DI (`AppContainer`) architecture. Pure Kotlin semantic version parsing and state modeling live in `domain/model/AppUpdateModels.kt`; network/file/Android installer I/O lives in `data/update/`; coordination, throttling, and persistence live in `data/repository/AppUpdateRepository.kt` + `PitakaPreferences`; and Compose UI lives in `ui/app/AppUpdateDialog.kt` + `ui/settings/SettingsScreen.kt`. Zero new third-party dependencies — uses JDK `HttpURLConnection` and existing `kotlinx.serialization.json`.

**Tech Stack:** Kotlin 2.2, Jetpack Compose + Material 3, Coroutines/Flow, kotlinx-serialization-json, Android `FileProvider` & `REQUEST_INSTALL_PACKAGES`, Gradle release `signingConfigs`, GitHub Actions.

**Spec:** `docs/superpowers/specs/2026-12-17-in-app-updates-design.md`

## Global Constraints

- Never change `applicationId` (`com.pitaka.app`), `PitakaDatabase` package (`com.pitaka.app.data.local`), or `DATABASE_NAME` (`pitaka.db`).
- Keep financial data 100% local in Room; network access is strictly read-only GET to GitHub Releases and HTTPS APK download.
- Only accept `https://` APK download URLs.
- All unit and Robolectric Compose tests must remain fast and pass completely offline without live network calls.
- Respect reduced motion (`rememberReducedMotionEnabled()`), minimum 48dp touch targets, and Light/Dark theme tokens (`PitakaThemeDefaults`).

## Review Focus

1. **Numeric semver ordering (`0.10.0` vs `0.2.0`) & `v` prefix / suffixes (`v0.2.0`, `v0.2.0-beta.1`):** Lexicographical string comparison would treat `"0.10.0" < "0.2.0"`. Covered in Task 1 unit tests.
2. **Non-HTTPS or missing `.apk` asset in a GitHub Release:** A draft/pre-release, non-APK release, or `http://` URL must never trigger an update prompt or insecure download. Covered in Task 2 unit tests.
3. **Partial/cancelled download cleanup & stale cached APK removal:** Cancelling mid-download or failing mid-stream must delete the partial temp file so a corrupt APK is never handed to Android's installer. Covered in Task 2 unit tests.
4. **Silent launch check vs explicit manual check & "Later" dismissal:** Automatic launch check must honor the 6-hour throttle and dismissed version and stay silent on errors; tapping "Check for updates" in Settings must bypass throttle & dismissal and surface errors or "Up to date". Covered in Task 3 unit tests.
5. **Missing "Install unknown apps" permission & returning from Android Settings:** If `canRequestPackageInstalls()` is false, the pop-up must guide the user to Settings and automatically retry launching the installer on resume without losing the downloaded APK. Covered in Task 5 UI tests.

---

### Task 1: Pure Kotlin Version & Update Domain Models

**Files:**
- Create: `app/src/main/java/com/pitaka/app/domain/model/AppUpdateModels.kt`
- Test: `app/src/test/java/com/pitaka/app/domain/model/AppUpdateModelsTest.kt`

**Interfaces:**
- Produces:
  - `data class AppVersion(val major: Int, val minor: Int, val patch: Int) : Comparable<AppVersion>` with `companion object { fun parse(raw: String): AppVersion? }`
  - `data class AvailableUpdate(val versionName: String, val tagName: String, val releaseNotes: String, val apkDownloadUrl: String, val apkSizeBytes: Long, val assetName: String)`
  - `sealed interface AppUpdateState`: `Idle`, `Checking(val isManual: Boolean)`, `UpToDate(val currentVersionName: String)`, `Available(val update: AvailableUpdate, val currentVersionName: String, val showDialog: Boolean)`, `Downloading(val update: AvailableUpdate, val downloadedBytes: Long, val totalBytes: Long)`, `NeedsInstallPermission(val update: AvailableUpdate, val apkFilePath: String)`, `ReadyToInstall(val update: AvailableUpdate, val apkFilePath: String)`, `Error(val message: String, val update: AvailableUpdate? = null)`
  - `fun formatUpdateByteSize(bytes: Long): String`

- [ ] **Step 1:** Write failing unit tests in `AppUpdateModelsTest.kt` asserting:
  - `AppVersion.parse("v0.2.0")` == `AppVersion(0, 2, 0)` and `AppVersion.parse("0.10.0")!! > AppVersion.parse("0.2.0")!!`
  - `AppVersion.parse("1.2")` == `AppVersion(1, 2, 0)`, `AppVersion.parse("v1.2.3-rc1")` == `AppVersion(1, 2, 3)`, invalid strings return `null`
  - `formatUpdateByteSize` formats bytes/KB/MB cleanly (`12_582_912L` -> `"12.0 MB"`, `512_000L` -> `"500 KB"`, `0L` -> `""`)
- [ ] **Step 2:** Run `.\gradlew.bat :app:testDebugUnitTest --tests "com.pitaka.app.domain.model.AppUpdateModelsTest"` and verify failure.
- [ ] **Step 3:** Implement `AppUpdateModels.kt`.
- [ ] **Step 4:** Re-run `AppUpdateModelsTest` and verify PASS.

---

### Task 2: GitHub Release Fetcher, Streaming APK Downloader & FileProvider Installer

**Files:**
- Create: `app/src/main/java/com/pitaka/app/data/update/UpdateReleaseSource.kt`
- Create: `app/src/main/java/com/pitaka/app/data/update/GitHubReleaseUpdateSource.kt`
- Create: `app/src/main/java/com/pitaka/app/data/update/ApkDownloader.kt`
- Create: `app/src/main/java/com/pitaka/app/data/update/ApkInstaller.kt`
- Test: `app/src/test/java/com/pitaka/app/data/update/GitHubReleaseUpdateSourceTest.kt`
- Test: `app/src/test/java/com/pitaka/app/data/update/ApkDownloaderTest.kt`

**Interfaces:**
- Consumes: `AvailableUpdate`, `AppVersion`
- Produces:
  - `interface UpdateReleaseSource { suspend fun fetchLatestRelease(): Result<AvailableUpdate?> }`
  - `class GitHubReleaseUpdateSource(private val repositorySlug: String, private val httpGet: (String) -> String = ...)` with `internal fun parseReleaseJson(rawJson: String): AvailableUpdate?`
  - `interface ApkFileDownloader { suspend fun download(update: AvailableUpdate, onProgress: (downloadedBytes: Long, totalBytes: Long) -> Unit): Result<File>; fun cleanupOldDownloads() }`
  - `class ApkDownloader(private val updatesDir: File, private val openStream: (String) -> Pair<InputStream, Long> = ...)`
  - `class ApkInstaller(private val context: Context)` with `fun canRequestPackageInstalls(): Boolean`, `fun createUnknownSourcesSettingsIntent(): Intent`, `fun createInstallIntent(apkFile: File): Intent`, `fun launchInstall(apkFile: File): Result<Unit>`

- [ ] **Step 1:** Write failing unit tests in `GitHubReleaseUpdateSourceTest.kt` asserting:
  - Valid GitHub release JSON with `.apk` asset over `https://` parses tag, normalized versionName, release notes, URL, size, and asset name.
  - Draft or prerelease JSON returns `null`.
  - Release without any `.apk` asset returns `null`.
  - Release with `http://` (non-HTTPS) download URL returns `null`.
  - Blank repository slug returns `Result.success(null)` without calling network.
- [ ] **Step 2:** Write failing unit tests in `ApkDownloaderTest.kt` asserting:
  - Streams bytes into `updatesDir/pitaka-update.apk`, invokes `onProgress`, rejects `http://` URLs, and deletes partial `.part` file on error/cancellation without leaving a corrupt `.apk`.
- [ ] **Step 3:** Run both tests and verify failure.
- [ ] **Step 4:** Implement `UpdateReleaseSource.kt`, `GitHubReleaseUpdateSource.kt`, `ApkDownloader.kt`, and `ApkInstaller.kt`.
- [ ] **Step 5:** Re-run tests and verify PASS.

---

### Task 3: Update Preferences & `AppUpdateRepository`

**Files:**
- Modify: `app/src/main/java/com/pitaka/app/data/preferences/PitakaPreferences.kt`
- Create: `app/src/main/java/com/pitaka/app/data/repository/AppUpdateRepository.kt`
- Test: `app/src/test/java/com/pitaka/app/data/repository/AppUpdateRepositoryTest.kt`

**Interfaces:**
- Consumes: `UpdateReleaseSource`, `ApkFileDownloader`, `AvailableUpdate`, `AppUpdateState`, `AppVersion`, `PitakaPreferences`
- Produces:
  - `PitakaPreferences`: `lastUpdateCheckMillis`, `dismissedUpdateVersion`, `recordUpdateCheck(Long)`, `setDismissedUpdateVersion(String?)`
  - `AppUpdateRepository`:
    - `val currentVersionName: String`
    - `val state: StateFlow<AppUpdateState>`
    - `suspend fun checkForUpdates(manual: Boolean)`
    - `fun dismissPromptForVersion(versionName: String)`
    - `fun openPromptForAvailableUpdate()`
    - `fun startDownload(scope: CoroutineScope, canInstallPackages: () -> Boolean)`
    - `fun cancelDownload()`
    - `fun markPermissionGrantedAndReady()`
    - `fun clearTransientError()`

- [ ] **Step 1:** Write failing unit tests in `AppUpdateRepositoryTest.kt` asserting:
  - Newer release transitions state to `Available(..., showDialog = true)`.
  - Equal or older release transitions manual check to `UpToDate` and automatic check to `Idle`.
  - Automatic check honors 6-hour throttle and dismissed version (`showDialog = false` when dismissed, still keeps `Available` so Settings shows badge); manual check bypasses both and forces `showDialog = true`.
  - Automatic check failure stays `Idle` (silent); manual check failure transitions to `Error`.
  - Download flow reports progress and transitions to `ReadyToInstall` when `canInstallPackages()` is true or `NeedsInstallPermission` when false; cancelling returns to `Available`.
- [ ] **Step 2:** Run `AppUpdateRepositoryTest` and verify failure.
- [ ] **Step 3:** Add preference helpers to `PitakaPreferences.kt` and implement `AppUpdateRepository.kt`.
- [ ] **Step 4:** Re-run `AppUpdateRepositoryTest` and verify PASS.

---

### Task 4: Manifest, FileProvider, Gradle Release Signing, BuildConfig & GitHub Actions Workflow

**Files:**
- Create: `app/src/main/res/xml/update_file_paths.xml`
- Modify: `app/src/main/AndroidManifest.xml`
- Modify: `app/build.gradle.kts`
- Modify: `.gitignore`
- Create: `keystore.properties.example`
- Create: `.github/workflows/release.yml`

**Interfaces:**
- Produces:
  - `BuildConfig.VERSION_NAME`, `BuildConfig.VERSION_CODE`, `BuildConfig.UPDATE_GITHUB_REPO` (default `"QuantumTan/Pitaka"`, overridable via Gradle property `pitaka.updateGithubRepo`)
  - `FileProvider` with authority `${applicationId}.fileprovider` exposing `cache-path` `updates/`
  - `signingConfigs.release` reading from `keystore.properties` (or CI env vars `PITAKA_KEYSTORE_PATH`, `PITAKA_KEYSTORE_PASSWORD`, `PITAKA_KEY_ALIAS`, `PITAKA_KEY_PASSWORD`)
  - `.github/workflows/release.yml` triggered on `v*` tags to build signed release APK and publish GitHub Release.

- [ ] **Step 1:** Create `update_file_paths.xml` and update `AndroidManifest.xml` (`INTERNET`, `ACCESS_NETWORK_STATE`, `REQUEST_INSTALL_PACKAGES`, `<provider>`).
- [ ] **Step 2:** Update `app/build.gradle.kts` (`buildConfig = true`, `UPDATE_GITHUB_REPO`, `signingConfigs.release`) and `.gitignore` (`keystore.properties`, `*.jks`, `*.keystore`), plus `keystore.properties.example`.
- [ ] **Step 3:** Create `.github/workflows/release.yml`.
- [ ] **Step 4:** Run `.\gradlew.bat :app:compileDebugKotlin :app:compileReleaseKotlin` to verify both variants compile cleanly without a local keystore present.

---

### Task 5: In-App Update Pop-Up (`AppUpdateDialog`), DI Wiring & Settings "App updates" Section

**Files:**
- Create: `app/src/main/java/com/pitaka/app/ui/app/AppUpdateDialog.kt`
- Modify: `app/src/main/java/com/pitaka/app/di/AppContainer.kt`
- Modify: `app/src/main/java/com/pitaka/app/ui/app/AppViewModel.kt`
- Modify: `app/src/main/java/com/pitaka/app/ui/app/PitakaApp.kt`
- Modify: `app/src/main/java/com/pitaka/app/ui/settings/SettingsUiState.kt`
- Modify: `app/src/main/java/com/pitaka/app/ui/settings/SettingsViewModel.kt`
- Modify: `app/src/main/java/com/pitaka/app/ui/settings/SettingsScreen.kt`
- Test: `app/src/test/java/com/pitaka/app/ui/app/AppUpdateDialogTest.kt`

**Interfaces:**
- Consumes: `AppUpdateRepository`, `ApkInstaller`, `AppUpdateState`
- Produces:
  - `@Composable fun AppUpdateDialog(state: AppUpdateState, onUpdateNow: () -> Unit, onLater: () -> Unit, onCancelDownload: () -> Unit, onOpenInstallPermissionSettings: () -> Unit, onInstallNow: () -> Unit, onRetry: () -> Unit, onDismissError: () -> Unit)`
  - Automatic `LaunchedEffect` check in `PitakaApp` + `LifecycleResumeEffect` resume install when returning from Android's unknown-sources settings.
  - "App updates" row in `SettingsScreen` showing current version, status badge/subtitle, and "Check for updates" trigger.

- [ ] **Step 1:** Write failing Compose UI tests in `AppUpdateDialogTest.kt` verifying:
  - `Available(showDialog = true)` renders `"Update available"`, version transition, release notes, `"Update now"` and `"Later"` buttons.
  - `Downloading` renders progress bar, percentage, size text, and `"Cancel"` button.
  - `NeedsInstallPermission` renders `"Allow app installs"` guidance and opens settings callback.
  - `ReadyToInstall` renders `"Install update"` button.
- [ ] **Step 2:** Run `AppUpdateDialogTest` and verify failure.
- [ ] **Step 3:** Implement `AppUpdateDialog.kt`, wire `AppContainer`, `AppViewModel`, `PitakaApp`, `SettingsViewModel`, and `SettingsScreen`.
- [ ] **Step 4:** Re-run `AppUpdateDialogTest`, `SettingsScreenTest`, and `PitakaBackNavigationTest`.

---

### Task 6: Full Suite Verification & Final Check

- [ ] **Step 1:** Run the entire project unit test suite (`.\gradlew.bat :app:testDebugUnitTest`).
- [ ] **Step 2:** Run `.\gradlew.bat :app:assembleDebug :app:assembleRelease` to confirm both debug and release APKs build cleanly.
- [ ] **Step 3:** Verify `git status` and ensure no secrets or stray build artifacts are present.
