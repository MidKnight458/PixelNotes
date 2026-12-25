# Pixel Notes Project Memory

Living memory document maintained across sessions to keep context compact and accurate. Read at session start and update before every release.

## Current State
- **Repository:** `https://github.com/MidKnight458/PixelNotes`
- **Package / Application ID:** `com.midknight.pixelnotes`
- **Current Release:** `v1.9.0` (`versionCode = 17`, `versionName = "1.9.0"`)
- **Previous Releases:** `v1.8.0` (`versionCode = 16`), `v1.7.0` (`versionCode = 15`), `v1.6.1` (`versionCode = 14`), `v1.6.0` (`versionCode = 13`), `v1.5.0` (`versionCode = 12`), `v1.4.2-beta` (`versionCode = 11`)
- **Verification Status:** `87/87` unit, security, geometry, USI 2.0 math, haptic, persistence, appearance, and Robolectric Compose UI tests passing; `lintDebug` passing with `0` errors; zero comments in new/modified Kotlin files.
- **Min / Target / Compile SDK:** `29` / `36` / `36`
- **Stack:** Kotlin `2.2.10`, Jetpack Compose BOM `2026.02.01`, Material 3 `1.4.0` + `material3-window-size-class:1.4.0`, AGP `9.3.1`, Gradle `9.5.0`, Room `2.8.4` (DB v15), Gson `2.10.1`, Coil `2.6.0`, Credentials `1.6.0`, Google Drive API v3.

## Architecture Map
- **Entry & Shell:** `MainActivity.kt` (single Activity, adaptive `PermanentNavigationDrawer` on `WindowWidthSizeClass.Expanded` vs `ModalNavigationDrawer`, `PredictiveBackHandler` supporting Settings sub-screen back navigation, `AppAppearanceViewModel` wiring into `PixelNotesTheme`, shell-level `AppUpdateDialog` host, `ON_RESUME` permission refresh, `MorphingLoaderOverlay`).
- **Launcher & Brand Assets (`res/`):** Google 2025/2026 fluid-gradient adaptive icon (`drawable/ic_launcher_background.xml`, `drawable/ic_launcher_foreground.xml`), Android 13+ monochrome themed icon (`drawable/ic_launcher_monochrome.xml`, wired in `mipmap-anydpi/ic_launcher*.xml`), and regenerated antialiased PNG mipmaps (`mipmap-mdpi` through `mipmap-xxxhdpi`).
- **Docs (`docs/`):** `FIREBASE_DRIVE_REALTIME_SYNC.md` validating Cloud Firestore (`strokeBatches` avoiding 1 MiB limit) + Google Drive hybrid realtime sync for Android and a future Web client.
- **Appearance & Supporter Module (`features/appearance/`):**
  - `AppAppearanceModels.kt`, `AppAppearancePreferencesStore.kt`, `AppAppearanceViewModel.kt`: persisted theme mode (`System`/`Light`/`Dark`), Material You dynamic color toggle, AMOLED pitch black toggle, 8 fixed accent color palettes, Google One–style supporter ring flag, onboarding completion flag, `NotesViewMode` (`Grid`/`Small grid`/`List`/`Compact list`), and `PAYPAL_SUPPORT_URL`.
- **Theme System (`ui/theme/`):**
  - `Color.kt`: full Material 3 light/dark semantic color roles plus `colorSchemeForPalette()` for all 8 fixed palettes (`Cobalt Blue`, `Indigo`, `Violet`, `Crimson Rose`, `Terracotta`, `Amber Gold`, `Emerald`, `Ocean Teal`) and `applyPitchBlackAmoled()`.
  - `Type.kt`: complete `PixelNotesTypography` scale.
  - `Shape.kt`: coherent `PixelNotesShapes` (`8/12/16/24/28.dp`).
  - `Motion.kt`: `PixelNotesMotion` spring specs (used because `MaterialExpressiveTheme`/`motionScheme` are `internal` in stable `material3:1.4.0`).
  - `Theme.kt`: `PixelNotesTheme` supporting `AppAppearanceState` (`System`/`Light`/`Dark`, dynamic color on API 31+, 8 fixed palettes, true `#000000` AMOLED dark mode) and edge-to-edge light/dark system bar appearance.
- **Screens (`ui/screens/`):**
  - `NotesScreen.kt`: M3 pill search bar with `SupporterAvatar`, folder header + count summary + back chip, empty state with quick create CTA, labeled FAB action pills, clean `ProfileDialog` with `SupporterAvatar`, swipe-to-select + 60fps autoscroll, `PullToRefreshBox`, `AppUpdateBanner`.
  - `DrawingScreen.kt`: capsule `DrawingTopBar` matching bottom toolbar (compact phone layout with overflow menu + wide tablet layout with title pill), unified 2-finger pinch/pan/scroll viewport with focal-point math and spring zoom-out snap-back, zoom reset pill, `Show tools` pill, collapsible `PagesSidebar` (overlay drawer on phone, side-by-side on tablet), cached `PdfPageBackground` (`PdfBitmapCache`), `RECORD_AUDIO` + `AudioRecordingBar` + `FloatingAudioPlayer`, working PDF/pxnote Save & Share.
  - `SettingsScreen.kt` + `SettingsSubScreens.kt`: redesigned 2-level Settings Hub (`Workspace` and `Application` sections) navigating cleanly to `Cloud sync & backups`, `Storage management`, `Custom fonts`, `Personalization` (live preview, theme mode selector, dynamic colors toggle, AMOLED pitch black toggle, 8-swatch palette grid), `Support Pixel Notes` (PayPal tip CTA + toggleable blue supporter ring preview), `App updates` (`AppUpdateSettingsCard`), and `Welcome guide`.
  - `WelcomeGuideScreen.kt`: replayable 4-step welcome tour with custom wavy step progress indicator, overview cards, inline theme picker, automatic update toggle, and optional support/supporter ring step.
- **Components (`ui/components/`):**
  - `PageThumbnailPreview.kt` + `PagesSidebar.kt`: miniature page preview renderer (canvas color, template, images, text bars, vector strokes) and collapsible Samsung Notes–style pages sidebar (long-press drag reorder, add before/after, copy, paste, duplicate, move up/down/top/bottom, templates, undoable clear page, delete).
  - `SupporterAvatar.kt`: Google One–style glowing blue-cyan-periwinkle sweep-gradient ring around the user's circular profile avatar with inner surface gap and accessibility state semantics.
  - `ExpressiveComponents.kt`: real M3 `Button`, `FilledIconButton`, `FilledIconToggleButton`, `FloatingActionButton`, `ExtendedFloatingActionButton` with spring corner feedback, native ripple, TalkBack semantics, and non-deprecated `TooltipAnchorPosition.Above`.
  - `AudioNoteOverlay.kt`: `AudioRecordingBar` and `FloatingAudioPlayer` (wrapping `AudioPlayerSlider` / `WavySlider`).
  - `MorphingLoader.kt`: `MorphingLoaderIndicator` and single-scrim `MorphingLoaderOverlay`.
  - `NoteCard.kt`, `FolderCard.kt`: semantic containers with selection check badges, `semantics { selected }`, canvas/PDF/audio badges.
  - `SideMenu.kt`: official `NavigationDrawerItem` rows supporting both modal and permanent drawer sheets.
  - `DrawingCanvas.kt`: unified stylus + full single-finger tool engine with USI 2.0 precision fixes (smooth monotonic pressure curve, `0f` lift spike suppression, hover nib preview, active palm rejection, barrel button selection, tail eraser width isolation, jitter-proof shape snap with `shapeType = 1`, `evLoop` multi-touch loop fix, `LaunchedEffect` camera reset).
- **Domain & Security (`domain/`):**
  - `ZipSecurity.kt`: Zip Slip canonical boundary checks, filename sanitization, bounded stream copying, archive pre-validation.
  - `CanvasViewportMath.kt`: pure USI 2.0 pressure mapping/smoothing, palm rejection & multi-touch cooldown windows, and focal-point-invariant paginated/infinite pinch-pan math.
  - `DrawingGeometry.kt`: segment-based stroke eraser hit-testing, selection corner/box hit-testing, audio duration formatting.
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
  - `pixel_notes_appearance_prefs`: `theme_mode`, `follow_system_colors`, `pitch_black_amoled`, `color_palette`, `show_supporter_badge`, `has_completed_onboarding` (survives account switches and `signOut()`).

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
- **v1.9.0 (`versionCode = 17`):** Redesigned app logo with Google 2025/2026 fluid-gradient adaptive icon, Android 13+ monochrome themed icon, and regenerated PNG mipmaps (`mdpi`–`xxxhdpi`); migrated all 14 UI files to unified Material 3 Expressive Rounded icons (`Icons.Rounded.*` / `Icons.AutoMirrored.Rounded.*`); hardened `HapticManager` (nullable `Vibrator?`, `hasVibrator()`, safe `try/catch`) and wired haptic feedback across menus, dialogs, buttons, and overlays (removing duplicate haptics); fixed `DrawingTopBar` overlapping `PagesSidebar` on compact phones (`zIndex` layering) plus smooth `tabletSidebarOffset` on wide screens, fixed `PageThumbnailPreview` proportional A4 layout via `BoxWithConstraints`, removed dark semi-opaque backdrop on disabled transparent `ExpressiveIconButton`s, and removed double system-bar padding inside `PagesSidebar`; added `docs/FIREBASE_DRIVE_REALTIME_SYNC.md` architecture research; added 3 new tests (**87 total tests passing**).
- **v1.8.0 (`versionCode = 16`):** Redesigned portrait `DrawingTopBar` capsule matching bottom bar, collapsible Samsung Notes–style `PagesSidebar` with live `PageThumbnailPreview` thumbnails and full page ops (add before/after, copy, paste, duplicate, drag reorder, move up/down/top/bottom, templates, undoable clear, delete, undo/redo index remapping), unified 2-finger pinch/pan/scroll gestures with `CanvasViewportMath` and spring snap-back, persisted home screen `NotesViewMode` switcher (`Grid`, `Small grid`, `List`, `Compact list`), and millimeter-level USI 2.0 stylus precision fixes (monotonic pressure curve, lift-spike smoothing, hover nib preview, palm rejection window, barrel-button select, tail eraser width isolation, jitter-proof shape snap, `shapeType` rendering fix, segment-based stroke eraser, Infinite Canvas loop fix) plus 15 new tests (**84 total tests passing**).
- **v1.7.0 (`versionCode = 15`):** Redesigned 2-level Settings Hub (`Workspace` / `Application`) with dedicated sub-screens, Personalization themes (System/Light/Dark, Material You toggle, true `#000000` AMOLED pitch black, 8 fixed accent palettes with live preview), Support Pixel Notes with PayPal QR link (`https://www.paypal.com/qrcodes/p2pqrc/3FGSKN683SWL8`) and Google One–style blue glowing supporter avatar ring (`SupporterAvatar` wired into `NotesScreen`, `ProfileDialog`, and live previews), replayable 4-step `WelcomeGuideScreen` with wavy progress indicator, isolated `pixel_notes_appearance_prefs`, and 14 new unit & Robolectric Compose UI tests (**69 total tests passing**).
- **v1.6.1 (`versionCode = 14`):** Fixed duplicate note creation when exiting the editor (removed double `saveCurrentNote()` + `onBack()` call in `DrawingScreen`, added `saveMutex`, per-session `editorSessionId`/`sessionSavedNoteIds` tracking, `isClosingCurrentSession` guard, PDF import session ordering fix, and `addFloatingImageToPage` session check) plus 5 regression tests in `NotesViewModelSaveTest` (**55 total tests passing**).
- **v1.6.0 (`versionCode = 13`):** Full Material 3 redesign (semantic light/dark color roles, typography, shapes, `PixelNotesMotion`, adaptive `PermanentNavigationDrawer` on Expanded windows, accessible M3 controls, single-scrim `MorphingLoaderOverlay`, segmented tool controls, labeled FAB pills), Zip Slip & backup hardening (`ZipSecurity`, staging-first restore, safe DB snapshot), fixed in-editor PDF/pxnote Save & Share, full finger mode supporting all 5 tools, `PdfBitmapCache` LRU caching, floating audio recording & wavy playback UI wired into `DrawingScreen`, note rename dialog, and expanded suite of **50 passing tests**.
- **v1.5.0 (`versionCode = 12`):** Native Android in-app auto-updater using GitHub Releases, production release keystore configured, Google Web Client ID configured, local release script, `WORKFLOW.md`, `PROJECT_MEMORY.md`, and updated `GEMINI.md` rules.
- **v1.4.2-beta (`versionCode = 11`):** Swipe-to-select overhaul, 60fps autoscroll, haptics audit, stability fixes, virtual PDF pagination, Room 2.8.4.
