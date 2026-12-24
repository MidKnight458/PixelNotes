# Pixel Notes Project Memory

Living memory document maintained across sessions to keep context compact and accurate. Read at session start and update before every release.

## Current State
- **Repository:** `https://github.com/MidKnight458/PixelNotes`
- **Package / Application ID:** `com.midknight.pixelnotes`
- **Current Release:** `v1.5.0` (`versionCode = 12`, `versionName = "1.5.0"`)
- **Verification Status:** `23/23` unit & Robolectric Compose UI tests passing; `lintDebug` passing with `0` errors.
- **Previous Release:** `v1.4.2-beta` (`versionCode = 11`)
- **Min / Target / Compile SDK:** `29` / `36` / `36`
- **Stack:** Kotlin `2.2.10`, Jetpack Compose BOM `2026.02.01`, Material 3 Expressive, AGP `9.3.1`, Gradle `9.5.0`, Room `2.8.4` (DB v15), Gson `2.10.1`, Coil `2.6.0`, Credentials `1.6.0`, Google Drive API v3.

## Architecture Map
- **Entry & Shell:** `MainActivity.kt` (single Activity, integer screen routing: `0` = `NotesScreen`, `1` = `DrawingScreen`, `2` = `SettingsScreen`, `PredictiveBackHandler`, shell-level `AppUpdateDialog` host, `ON_RESUME` permission refresh).
- **Screens:**
  - `ui/screens/NotesScreen.kt`: home library grid, swipe-to-select, search bar, profile/sync dialog, `AppUpdateBanner`, `PullToRefreshBox`.
  - `ui/screens/DrawingScreen.kt`: A4 virtual-paginated editor + 50x Infinite Canvas editor, floating toolbars, paper styles, color picker, text editor dialog.
  - `ui/screens/SettingsScreen.kt`: scrollable `LazyColumn` hosting `AppUpdateSettingsCard`, storage orphan cleanup, and custom font manager.
- **ViewModels:**
  - `ui/viewmodels/NotesViewModel.kt` (1,597 lines): notes, folders, drawing tools, undo/redo, audio recording/playback, PDF import, `.pxnote` import/export, local backup, Google Drive sync/merge.
  - `features/updates/presentation/AppUpdateViewModel.kt`: owns `AppUpdateController` lifecycle and exposes `StateFlow<AppUpdateState>`.
- **Auto-Updater Module (`features/updates/`):**
  - `domain/AppUpdateInfo.kt`: `AppVersion`, `AppUpdateInfo`, `ApkInstallLaunchResult`, `UpdateCacheCleanupResult`, `UpdateDownloadCancelledException`, `UpdateDownloadCancelToken`.
  - `data/UpdateHttpClient.kt`: `UpdateHttpClient` / `UpdateHttpResponse` interfaces + `JavaNetUpdateHttpClient` (`HttpURLConnection`, `instanceFollowRedirects = false`).
  - `data/AppUpdatePlatformBridge.kt`: `AndroidAppUpdatePlatformBridge` (API 33+ `PackageInfoFlags`, API 26+ `canRequestPackageInstalls`, `ACTION_MANAGE_UNKNOWN_APP_SOURCES`, `FileProvider` APK installer, trusted external URL launcher, network check).
  - `data/GitHubUpdateService.kt`: GitHub Releases latest endpoint, strict HTTPS/host/redirect allowlist (`github.com`, `api.github.com`, `*.githubusercontent.com`, max 5 hops), 250 MB cap, sanitized filename + canonical path boundary check, atomic `.part` -> `.apk` and `.tmp` -> `update_meta.json`, 7-day cache cleanup, injectable test hooks.
  - `presentation/AppUpdatePreferencesStore.kt`: dedicated `pixel_notes_update_prefs` `SharedPreferences` isolated from `pixel_notes_prefs`.
  - `presentation/AppUpdateState.kt`: immutable UI state with computed `hasUpdate`, `isReadyToInstall`, `downloadPercent`.
  - `presentation/AppUpdateController.kt`: initialization, single silent check, background auto-download, epoch + cancel token tracking, ~100ms throttled progress, one-shot `pendingInstallPromptTag` per release tag.
  - `ui/AppUpdateDialog.kt`, `ui/AppUpdateBanner.kt`, `ui/AppUpdateSettingsCard.kt`: Material 3 Expressive update UI.
- **Database (`data/`):** Room v15 (`pixel_notes_database`), entities `Note`, `PageEntity`, `FolderEntity`, `CustomFont`, WAL backup snapshots via `VACUUM INTO`.
- **Storage & FileProvider (`res/xml/file_paths.xml`):**
  - Internal files: `audio_notes/`, `custom_fonts/`, `imported_pdfs/`, `inserted_images/`.
  - Cache files exposed via `${applicationId}.fileprovider`: `pdfs/` (`shared_pdfs`), `pixelnotes_updates/` (`app_updates`).
- **Preferences:**
  - `pixel_notes_prefs`: user auth profile, recent colors, eraser width (cleared on `signOut()`).
  - `pixel_notes_update_prefs`: `auto_download_enabled` (survives account switches and `signOut()`).

## Known Technical Debt & Bugs (Backlog)
- **Security — Zip Slip Validation:** `CloudSyncManager.extractBackupZip`, `SingleNotePackage.importNote`, and `NotesViewModel.mergeCloudData` extract ZIP entries without canonical path boundary verification.
- **Bug — Editor Export Menu:** `DrawingScreen.kt` lines 382–397 use `Uri.parse("content://fake")` and non-null assertion `selectedNoteWithPages!!`.
- **Performance — PDF Caching:** `PdfPageBackground` re-opens `PdfRenderer` per render without an LRU bitmap cache or explicit bitmap recycling.
- **UX — Audio UI:** Recording/playback logic in `NotesViewModel` and `AudioPlayerSlider` exist, but UI controls are not wired into `DrawingScreen`.
- **UX — Finger Drawing Modes:** Finger input in `DrawingCanvas` only draws strokes (ignores Text, Selection, and Stroke Eraser tools).
- **Architecture — Monolithic ViewModel:** `NotesViewModel` (1,597 lines) holds `Context` and mixes DB, media, sync, and editor logic; consider splitting by domain.
- **Build — Release Optimization:** `buildTypes.release` sets `optimization.enable = false`; add R8 keep rules for Gson/Room/Drive models before enabling shrinking.

## Environment & Build Notes
- **Disk Layout:** 953.9 GB NVMe SSD (`nvme0n1p3` LVM2_member), root LV `ubuntu--vg-ubuntu--lv` currently sized to 100 GB (default Ubuntu installer cap). Expand anytime with `sudo lvextend -l +100%FREE /dev/ubuntu-vg/ubuntu-lv && sudo resize2fs /dev/ubuntu-vg/ubuntu-lv`.
- **Local Config Files (gitignored):**
  - `local.properties` (`sdk.dir=/home/midnai/Android/Sdk`).
  - `keystore.properties` (optional local release signing; falls back to debug signing when absent).
  - `secrets.properties` (optional `GOOGLE_WEB_CLIENT_ID`; falls back to empty value in `secrets.defaults.properties`).
- **Release Tooling:** `./scripts/release.sh vX.Y.Z`, authenticated `gh` CLI (`MidKnight458`).
- **JDK / Android SDK:** OpenJDK 17 (host) + Gradle toolchain JDK 21 (`~/.gradle/jdks`), Android SDK 34/35/36, build-tools 36.0.0.

## Release History
- **v1.5.0 (`versionCode = 12`):** Native Android in-app auto-updater using GitHub Releases, Material 3 Expressive update dialog/banner/settings card, pull-to-refresh update check, dedicated update preferences (`pixel_notes_update_prefs`), local release script (`scripts/release.sh`), 22 new unit & Robolectric Compose tests (23 total passing), `lintDebug` clean, `WORKFLOW.md`, `PROJECT_MEMORY.md`, and updated `GEMINI.md` rules.
- **v1.4.2-beta (`versionCode = 11`):** Swipe-to-select overhaul, 60fps autoscroll, haptics audit, stability fixes, virtual PDF pagination, Room 2.8.4.
