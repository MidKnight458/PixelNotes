#!/usr/bin/env bash
set -euo pipefail

if [ "$#" -ne 1 ]; then
    echo "Usage: ./scripts/release.sh vX.Y.Z" >&2
    exit 1
fi

VERSION_TAG="$1"
if [[ ! "$VERSION_TAG" =~ ^v[0-9]+\.[0-9]+\.[0-9]+$ ]]; then
    echo "Error: Version tag must match vX.Y.Z (got: $VERSION_TAG)" >&2
    exit 1
fi

VERSION_NAME="${VERSION_TAG#v}"
ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
cd "$ROOT_DIR"

if [ -z "${ANDROID_HOME:-}" ] && [ -d "$HOME/Android/Sdk" ]; then
    export ANDROID_HOME="$HOME/Android/Sdk"
fi

if ! command -v gh >/dev/null 2>&1; then
    echo "Error: gh CLI is required but not installed." >&2
    exit 1
fi

if ! gh auth status >/dev/null 2>&1; then
    echo "Error: gh CLI is not authenticated. Run 'gh auth login'." >&2
    exit 1
fi

if [ -n "$(git status --porcelain)" ]; then
    echo "Error: Git working tree is not clean. Commit or stash changes before releasing." >&2
    exit 1
fi

GRADLE_VERSION_NAME="$(grep -E 'versionName\s*=' app/build.gradle.kts | head -n1 | sed -E 's/.*"([^"]+)".*/\1/')"
if [ "$GRADLE_VERSION_NAME" != "$VERSION_NAME" ]; then
    echo "Error: app/build.gradle.kts versionName ($GRADLE_VERSION_NAME) does not match tag ($VERSION_NAME)." >&2
    exit 1
fi

HAS_RELEASE_KEYSTORE=0
if [ -f "keystore.properties" ] || [ -n "${PIXELNOTES_KEYSTORE_PATH:-}" ]; then
    HAS_RELEASE_KEYSTORE=1
fi

if [ "$HAS_RELEASE_KEYSTORE" -eq 0 ]; then
    if [ "${REQUIRE_RELEASE_SIGNING:-0}" = "1" ]; then
        echo "Error: REQUIRE_RELEASE_SIGNING=1 but no keystore.properties or PIXELNOTES_KEYSTORE_PATH found." >&2
        exit 1
    fi
    echo "Warning: No keystore.properties or PIXELNOTES_KEYSTORE_PATH found; release APK will use debug signing fallback." >&2
fi

echo "Running unit and UI tests..."
./gradlew testDebugUnitTest --no-daemon

if [ "${SKIP_LINT:-0}" != "1" ]; then
    echo "Running Android lint check..."
    ./gradlew lintDebug --no-daemon
fi

echo "Building release APK..."
./gradlew assembleRelease --no-daemon

APK_SOURCE="app/build/outputs/apk/release/app-release.apk"
if [ ! -f "$APK_SOURCE" ]; then
    echo "Error: Expected release APK not found at $APK_SOURCE" >&2
    exit 1
fi

mkdir -p build/releases
APK_OUT="build/releases/PixelNotes-${VERSION_TAG}.apk"
cp -f "$APK_SOURCE" "$APK_OUT"

HEAD_COMMIT="$(git rev-parse HEAD)"
if git rev-parse "$VERSION_TAG" >/dev/null 2>&1; then
    TAG_COMMIT="$(git rev-list -n 1 "$VERSION_TAG")"
    if [ "$TAG_COMMIT" != "$HEAD_COMMIT" ]; then
        echo "Error: Tag $VERSION_TAG already exists on commit $TAG_COMMIT (HEAD is $HEAD_COMMIT)." >&2
        exit 1
    fi
else
    git tag -a "$VERSION_TAG" -m "Release Pixel Notes ${VERSION_TAG}"
fi

echo "Pushing branch and tag to origin..."
git push origin HEAD
git push origin "$VERSION_TAG"

if gh release view "$VERSION_TAG" >/dev/null 2>&1; then
    echo "Uploading updated APK to existing GitHub Release $VERSION_TAG..."
    gh release upload "$VERSION_TAG" "$APK_OUT" --clobber
else
    echo "Creating GitHub Release $VERSION_TAG..."
    gh release create "$VERSION_TAG" "$APK_OUT" \
        --title "Pixel Notes ${VERSION_TAG}" \
        --generate-notes
fi

echo "Release $VERSION_TAG published successfully: $APK_OUT"
