# Pixel Notes Project Memory

Living memory document maintained across sessions to keep context compact and accurate. Read at session start and update before every release.

## Current State
- **Repository:** `https://github.com/MidKnight458/PixelNotes`
- **Package / Application ID:** `com.midknight.pixelnotes`
- **Current Release:** `v1.6.1` (`versionCode = 14`, `versionName = "1.6.1"`)
- **Previous Releases:** `v1.6.0` (`versionCode = 13`), `v1.5.0` (`versionCode = 12`), `v1.4.2-beta` (`versionCode = 11`)
- **Verification Status:** `55/55` unit, security, geometry, persistence, and Robolectric Compose UI tests passing; `lintDebug` passing with `0` errors; zero comments in new/rewritten Kotlin files.
- **Min / Target / Compile SDK:** `29` / `36` / `36`
- **Stack:** Kotlin `2.2.10`, Jetpack Compose BOM `2026.02.01`, Material 3 `1.4.0` + `material3-window-size-class:1.4.0`, AGP `9.3.1`, Gradle `9.5.0`, Room `2.8.4` (DB v15), Gson `2.10.1`, Coil `2.6.0`, Credentials `1.6.0`, Google Drive API v3.

## Architecture Map
- **Entry & Shell:** `MainActivity.kt` (single Activity, adaptive `PermanentNavigationDrawer` on `WindowWidthSizeClass.Expanded` vs `ModalNavigationDrawer`, `PredictiveBackHandler`, shell-level `AppUpdateDialog` host, `ON_RESUME` permission refresh, `MorphingLoaderOverlay`).
- **Theme System (`ui/theme/`):**
  - `Color.kt`: full Material 3 light/dark semantic color roles (`surfaceContainer*`, `tertiary`, `outlineVariant`, `errorContainer`, etc.).
  - `Type.kt`: complete `PixelNotesTypography` scale.
  - `Shape.kt`: coherent `PixelNotesShapes` (`8/12/16/24/28.dp`).
  - `Motion.kt`: `PixelNotesMotion` spring specs (used because `MaterialExpressiveTheme`/`motionScheme` are `internal` in stable `material3:1.4.0`).
  - `Theme.kt`: `PixelNotesTheme` with dynamic color support (API 31+) and edge-to-edge light/dark system bar appearance.
- **Screens (`ui/screens/`):**
  - `NotesScreen.kt`: M3 pill search bar, folder header + count summary + back chip, empty state with quick create CTA, labeled FAB action pills, clean `ProfileDialog`, swipe-to-select + 60fps autoscroll, `PullToRefreshBox`, `AppUpdateBanner`.
  - `DrawingScreen.kt`: cached `PdfPageBackground` (`PdfBitmapCache`), tappable rename note dialog, real Undo/Redo enabled states, working Save/Share PDF and `.pxnote` export menu, `RECORD_AUDIO` permission launcher + `AudioRecordingBar` + `FloatingAudioPlayer`, wired selection context menu, `SingleChoiceSegmentedButtonRow` + `SegmentedButton` tool options, page reorder Up/Down controls.
  - `SettingsScreen.kt`: calm grouped M3 containers hosting `AppUpdateSettingsCard`, Storage Management orphan cleanup, and Custom Fonts manager.
- **Components (`ui/components/`):**
  - `ExpressiveComponents.kt`: real M3 `Button`, `FilledIconButton`, `FilledIconToggleButton`, `FloatingActionButton`, `ExtendedFloatingActionButton` with spring corner feedback, native ripple, TalkBack semantics, and non-deprecated `TooltipAnchorPosition.Above`.
  - `AudioNoteOverlay.kt`: `AudioRecordingBar` and `FloatingAudioPlayer` (wrapping `AudioPlayerSlider` / `WavySlider`).
  - `MorphingLoader.kt`: `MorphingLoaderIndicator` and single-scrim `MorphingLoaderOverlay`.
  - `NoteCard.kt`, `FolderCard.kt`: semantic containers with selection check badges, `semantics { selected }`, canvas/PDF/audio badges.
  - `SideMenu.kt`: official `NavigationDrawerItem` rows supporting both modal and permanent drawer sheets.
  - `DrawingCanvas.kt`: unified stylus + full single-finger tool engine (Pen, Highlighter, Normal/Stroke Eraser, Text, Selection/Resize/Move/Context Menu) sharing `DrawingGeometry.kt` helpers.
- **Domain & Security (`domain/`):**
  - `ZipSecurity.kt`: Zip Slip canonical boundary checks, filename sanitization, bounded stream copying, archive pre-validation.
  - `DrawingGeometry.kt`: stroke eraser hit-testing, selection corner/box hit-testing, audio duration formatting.
  - `PdfBitmapCache.kt`: LRU bitmap cache for PDF page rendering with `.use {}` FD closing.
  - `CloudSyncManager.kt`: staging-first safe backup extraction (never wipes local data on invalid/malicious ZIP).
  - `SingleNotePackage.kt`: safe `.pxnote` export (sanitized filename in `cacheDir/pxnotes/`) and Zip Slip-protected import.
  - `PdfExporter.kt`: safe filename handling and `.use {}` FD closing.
- **Auto-Updater Module (`features/updates/`):**
  - `domain/AppUpdateInfo.kt`, `data/UpdateHttpClient.kt`, `data/AppUpdatePlatformBridge.kt`, `data/GitHubUpdateService.kt`, `presentation/AppUpdatePreferencesStore.kt`, `presentation/AppUpdateState.kt`, `presentation/AppUpdateController.kt`, `presentation/AppUpdateViewModel.kt`, `ui/AppUpdateDialog.kt`, `ui/AppUpdateBanner.kt`, `ui/AppUpdateSettingsCard.kt`.
- **Database (`data/`):** Room v15 (`pixel_notes_database`) with safe cache-confined `createBackupSnapshot` (`VACUUM INTO` + checkpoint copy fallback for older SQLite).
- **Storage & FileProvider (`res/xml/file_paths.xml`):**
  - Internal files: `audio_notes/`, `custom_fonts/`, `imported_pdfs/`, `inserted_images/`.
  - Cache files exposed via `${applicationId}.fileprovider`: `pdfs/` (`shared_pdfs`), `pxnotes/` (`shared_pxnotes`), `pixelnotes_updates/` (`app_updates`).
- **Preferences:**
  - `pixel_notes_prefs`: user auth profile, recent colors, eraser width (cleared on `signOut()`).
  - `pixel_notes_update_prefs`: `auto_download_enabled` (survives account switches and `signOut()`).

## Remaining Technical Debt & Backlog
- **Architecture — Monolithic ViewModel:** `NotesViewModel` mixes DB, media, sync, and editor state; split into focused ViewModels/repositories over time.
- **Build — Release Optimization:** `buildTypes.release` sets `optimization.enable = false`; add R8 keep rules for Gson/Room/Drive models before enabling shrinking.
- **Features — Canvas Layers & OCR:** Multi-layer canvas support, Lasso grouping, handwriting search/OCR.
- **Design Upgrade Opportunity:** When upgrading Compose BOM to include `material3:1.5.0+` stable, evaluate adopting native `MaterialExpressiveTheme`, `MotionScheme.expressive()`, and `LoadingIndicator`.

## Environment & Build Notes
- **Disk Layout:** 953.9 GB NVMe SSD (`nvme0n1p3` LVM2_member), root LV `ubuntu--vg-ubuntu--lv` sized to 100 GB (expand anytime with `sudo lvextend -l +100%FREE /dev/ubuntu-vg/ubuntu-lv && sudo resize2fs /dev/ubuntu-vg/ubuntu-lv`).
- **Local Config Files (gitignored, mode `0600`):**
  - `local.properties` (`sdk.dir=/home/midnai/Android/Sdk`).
  - `keystore.properties` -> `/home/midnai/.android/pixelnotes-release.jks` (`PKCS12`, RSA 4096, alias `pixelnotes`, DN `CN=Pixel Notes, O=MidKnight458`, SHA-1 `f295ba315202586e8b9ee2e1759e913b289e6325`).
  - `secrets.properties` (`GOOGLE_WEB_CLIENT_ID` for Google Cloud project `pixel-notes-518723`; `client_secret` intentionally not stored).
- **Release Tooling:** `REQUIRE_RELEASE_SIGNING=1 ./scripts/release.sh vX.Y.Z`, authenticated `gh` CLI (`MidKnight458`).

## Release History
- **v1.6.1 (`versionCode = 14`):** Fixed duplicate note creation when exiting the editor (removed double `saveCurrentNote()` + `onBack()` call in `DrawingScreen`, added `saveMutex`, per-session `editorSessionId`/`sessionSavedNoteIds` tracking, `isClosingCurrentSession` guard, PDF import session ordering fix, and `addFloatingImageToPage` session check) plus 5 regression tests in `NotesViewModelSaveTest` (**55 total tests passing**).
- **v1.6.0 (`versionCode = 13`):** Full Material 3 redesign (semantic light/dark color roles, typography, shapes, `PixelNotesMotion`, adaptive `PermanentNavigationDrawer` on Expanded windows, accessible M3 controls, single-scrim `MorphingLoaderOverlay`, segmented tool controls, labeled FAB pills), Zip Slip & backup hardening (`ZipSecurity`, staging-first restore, safe DB snapshot), fixed in-editor PDF/pxnote Save & Share, full finger mode supporting all 5 tools, `PdfBitmapCache` LRU caching, floating audio recording & wavy playback UI wired into `DrawingScreen`, note rename dialog, and expanded suite of **50 passing tests**.
- **v1.5.0 (`versionCode = 12`):** Native Android in-app auto-updater using GitHub Releases, production release keystore configured, Google Web Client ID configured, local release script, `WORKFLOW.md`, `PROJECT_MEMORY.md`, and updated `GEMINI.md` rules.
- **v1.4.2-beta (`versionCode = 11`):** Swipe-to-select overhaul, 60fps autoscroll, haptics audit, stability fixes, virtual PDF pagination, Room 2.8.4.
