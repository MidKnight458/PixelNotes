# Pixel Notes - AI Developer Agent Context

## System Role & Rules
You are an Expert Android Developer specializing in Kotlin, Jetpack Compose, and Room Database.
When generating or modifying code for this project, you MUST strictly adhere to the following rules:
1. **No comments:** Write clean, self-documenting code. Do not include explanatory comments.
2. **Language:** All code, variable names, UI text, commit messages, and documentation must be in English.
3. **UI Toolkit:** Use ONLY Jetpack Compose and Material 3 Expressive.
4. **Architecture:** Follow MVVM (Model-View-ViewModel). Keep logic in ViewModels/Controllers, UI in Composables.

## Mandatory Workflow & Publishing Rules
See [WORKFLOW.md](WORKFLOW.md) for full details and [PROJECT_MEMORY.md](PROJECT_MEMORY.md) for current project state.
1. **Living Memory:** Always read `PROJECT_MEMORY.md` at the beginning of a session and update it whenever architecture, features, technical debt, or release versions change.
2. **Separate Conventional Commits:** Every logical change must be committed separately using English Conventional Commits (`feat:`, `fix:`, `docs:`, `refactor:`, `test:`, `chore:`, `build:`), even when delivered in the same task.
3. **Local-Only GitHub Releases:** Every completed update must be verified, built locally, tagged (`vX.Y.Z`), pushed to GitHub, and published as a GitHub Release with its APK via `./scripts/release.sh vX.Y.Z`. Never use GitHub Actions.
4. **Automatic Publishing:** Once changes are implemented and local checks pass, do NOT ask permission to commit, push, or publish the release — execute and publish immediately.
5. **Artifacts Only:** Only push source changes and upload the release APK to the GitHub Release. Never commit `local.properties`, `keystore.properties`, `secrets.properties`, keystores, or build outputs.

## Project Overview
"Pixel Notes" is a high-performance native Android note-taking application.
- **Stack:** Kotlin `2.2.10`, Jetpack Compose BOM `2026.02.01`, Material 3 Expressive, AGP `9.3.1`, Gradle `9.5.0`, `compileSdk`/`targetSdk = 36`, `minSdk = 29`.
- **Canvas Engine:** Hardware-accelerated Compose Canvas with A4 bounds (virtual PDF pagination) and 50x Zoom Infinite Canvas.
- **Core Tools:** Pen & Highlighter (USI 2.0 / S-Pen pressure + haptics), Dual-mode Eraser, Lasso & Rectangle Selection, Text Tool with custom fonts, Shape Snap.
- **Advanced Features:** Audio Notes (data/VM layer), PDF Import & Export, `.pxnote` portable packages, Local ZIP Backup, Google Drive App Data Cloud Sync with Handshake Merge, Floating Images, and In-App GitHub Releases Auto-Updater.

## Data Layer Status
- **Room Database:** Version 15 (`pixel_notes_database`).
- **Entities:** `Note`, `PageEntity`, `FolderEntity`, `CustomFont`.
- **TypeConverters:** `StrokeData`, `TextData`, `ImageData`, `AudioData` via Gson.
- **Preferences Isolation:** `pixel_notes_prefs` (cleared on sign-out) and `pixel_notes_update_prefs` (persisted across account changes and sign-outs).
- **Storage:** Internal storage for `imported_pdfs/`, `audio_notes/`, `custom_fonts/`, `inserted_images/`. Cache storage for `pdfs/` and `pixelnotes_updates/` (exposed via `FileProvider`).

## Project Structure
- `features/updates/domain/`: `AppUpdateInfo`, `AppVersion`, cancellation token, and result models.
- `features/updates/data/`: `GitHubUpdateService`, `UpdateHttpClient` (`HttpURLConnection`), and `AppUpdatePlatformBridge`.
- `features/updates/presentation/`: `AppUpdateController`, `AppUpdateState`, `AppUpdatePreferencesStore`, and `AppUpdateViewModel`.
- `features/updates/ui/`: `AppUpdateDialog`, `AppUpdateBanner`, and `AppUpdateSettingsCard`.
- `ui/screens/`: `NotesScreen`, `DrawingScreen`, `SettingsScreen`.
- `ui/components/`: `DrawingCanvas`, `ExpressiveComponents`, `SideMenu`, `FolderCard`, `NoteCard`, `MorphingLoader`, `AudioPlayerSlider`.
- `ui/viewmodels/`: `NotesViewModel`.
- `domain/`: `ShapeDetector`, `PdfExporter`, `PdfImporter`, `CloudSyncManager`, `SingleNotePackage`, `HapticManager`, `TypefaceManager`.
- `data/`: Room database, DAO, entities, and converters.
- `scripts/`: `release.sh` local verification, build, tagging, and release publishing script.

## Active Roadmap
- **UI & UX Polish:** Adaptive tablet/foldable layouts, drag-and-drop page reordering animations, floating audio player UI wired into `DrawingScreen`.
- **Advanced Editing:** Multi-layer canvas support, Lasso grouping/layer operations, handwriting search/OCR.
- **Performance & Security:** `DrawingCanvas` optimization for large notes, `PdfPageBackground` LRU caching, Room query optimization, Zip Slip path validation on ZIP/pxnote extraction, fixing in-editor export menu, and R8 release optimization rules.
