# Pixel Notes Development & Release Workflow

This document defines the mandatory workflow for every update to Pixel Notes. All rules here apply permanently alongside [GEMINI.md](GEMINI.md) and [PROJECT_MEMORY.md](PROJECT_MEMORY.md).

## 1. Session Start & Living Memory
1. Read `PROJECT_MEMORY.md` before planning or modifying code to load current architecture, version state, known bugs, and environment notes without scanning the whole repository.
2. Update `PROJECT_MEMORY.md` before every release to record architecture changes, new features, fixed issues, test counts, and updated backlog items.

## 2. Commit Policy
- Every message, branch, code identifier, UI string, and doc must be in **English**.
- Use Conventional Commits:
  - `feat:` new feature or user-facing capability
  - `fix:` bug fix
  - `docs:` documentation updates (`README.md`, `GEMINI.md`, `WORKFLOW.md`, `PROJECT_MEMORY.md`)
  - `refactor:` internal restructuring without behavior change
  - `test:` unit, integration, or Compose UI tests
  - `chore:` tooling, scripts, maintenance
  - `build:` Gradle, dependencies, signing, version bumps
- Split changes into **separate atomic commits** by logical concern, even when completed in the same session.
- Never commit secrets, keystores, `local.properties`, `keystore.properties`, `secrets.properties`, or build artifacts (`build/releases/`, `app/release/`).

## 3. Local-Only Release Policy
- **No GitHub Actions** are used for building or releasing.
- Every completed update must be published automatically as a GitHub Release after local verification passes. Do not stop to ask whether to commit, push, or release.
- Bump both `versionCode` (strictly increasing integer) and `versionName` (`X.Y.Z` matching tag `vX.Y.Z`) in `app/build.gradle.kts` before running the release script.
- Release command:
  ```bash
  ./scripts/release.sh vX.Y.Z
  ```
- What `scripts/release.sh` does:
  1. Validates SemVer tag format `vX.Y.Z`, clean git working tree, matching `versionName` in `app/build.gradle.kts`, and authenticated `gh` CLI.
  2. Sets `ANDROID_HOME="$HOME/Android/Sdk"` if unset and present.
  3. Runs `./gradlew testDebugUnitTest` and `./gradlew lintDebug`.
  4. Runs `./gradlew assembleRelease`.
  5. Copies `app/build/outputs/apk/release/app-release.apk` to `build/releases/PixelNotes-vX.Y.Z.apk`.
  6. Creates an annotated tag `vX.Y.Z` (if absent), pushes the current branch and tag to `origin`.
  7. Publishes the GitHub Release via `gh release create` with `--generate-notes` (or updates the APK with `gh release upload --clobber` if the release already exists).

## 4. Signing & Secrets Configuration
These files are gitignored and stored strictly locally:

### `keystore.properties` (Release Signing)
Place at repository root (or provide env vars `PIXELNOTES_KEYSTORE_PATH`, `PIXELNOTES_KEYSTORE_PASSWORD`, `PIXELNOTES_KEY_ALIAS`, `PIXELNOTES_KEY_PASSWORD`):
```properties
storeFile=/absolute/path/to/your-release-keystore.jks
storePassword=YOUR_STORE_PASSWORD
keyAlias=YOUR_KEY_ALIAS
keyPassword=YOUR_KEY_PASSWORD
```
If absent, `app/build.gradle.kts` falls back to the debug signing config so local builds stay installable. Set `REQUIRE_RELEASE_SIGNING=1` when running `./scripts/release.sh` to enforce production keystore signing.

Note: Switching from a debug-signed APK to a release-keystore-signed APK requires one manual reinstall on device. Once all releases share the same keystore, in-app auto-updates upgrade cleanly in place.

### `secrets.properties` (Google Drive Sync)
Place at repository root to enable Google Sign-In and Drive sync:
```properties
GOOGLE_WEB_CLIENT_ID=your_google_web_client_id.apps.googleusercontent.com
```
When absent, `secrets.defaults.properties` supplies an empty string so compilation never breaks.

## 5. Quality & Security Checklist Before Every Release
- Zero comments in created/modified Kotlin source files.
- All unit and UI tests pass (`./gradlew testDebugUnitTest`).
- No new lint errors in `./gradlew lintDebug`.
- No hardcoded secrets or credentials in `git diff`.
- All path operations sanitize filenames and verify canonical directory boundaries.
- All network calls enforce HTTPS and strict host/redirect allowlists.
- `git status` is clean after committing and tagging.
