# Firebase + Google Drive Hybrid Realtime Sync Architecture Research

Research and validation report evaluating **Cloud Firestore + Google Drive** as the realtime synchronization backend for **Pixel Notes** across Android and a future Web client, while keeping offline-first reliability and zero-cost Spark free-tier viability.

---

## 1. Executive Verdict

**Recommended Architecture: Hybrid Cloud Firestore + Google Drive**

| Layer | Responsibility | Why It Fits |
| :--- | :--- | :--- |
| **Local Primary (Android)** | Room DB (v15) + `filesDir` | Zero-latency stylus ink, full offline editing, existing `.zip` / `.pxnote` portability. |
| **Local Primary (Future Web)** | IndexedDB (via Firestore persistent cache + OPFS/Cache API) | Mirrors offline-first guarantees on browsers and tablets. |
| **Realtime Metadata & Ink** | **Cloud Firestore** | Sub-second live snapshots, structured queries, offline write queue, native Web + Android SDKs, generous free Spark tier. |
| **Heavy Binary Assets** | **Google Drive API v3** | Free 15 GB user-owned quota for PDFs, inserted images, audio clips, and custom `.ttf`/`.otf` fonts. Zero Firebase Storage billing required. |

> **Verdict:** Valid and strongly recommended over Firestore-only (hits 1 GiB storage and Blaze billing quickly) or Drive-only (slow polling, high risk of overwriting concurrent edits, poor web realtime UX).

---

## 2. System Architecture Diagram

```mermaid
flowchart LR
    subgraph Android["Android Client (Pixel Notes)"]
        Room["Room DB v15 + filesDir"]
        SyncA["Hybrid Sync Coordinator"]
    end

    subgraph Web["Future Web Client"]
        IDB["IndexedDB + Cache API"]
        SyncW["Hybrid Sync Coordinator"]
    end

    subgraph Firebase["Firebase (Spark Free Tier)"]
        Auth["Firebase Auth (Google ID Token)"]
        FS["Cloud Firestore (Notes, Pages, strokeBatches, asset refs)"]
    end

    subgraph Drive["Google Drive (User Quota)"]
        Assets["Binary Blobs (PDFs, Images, Audio, Fonts)"]
    end

    Room <--> SyncA
    IDB <--> SyncW
    SyncA <--> Auth
    SyncW <--> Auth
    SyncA <-->|"onSnapshot / batched writes"| FS
    SyncW <-->|"onSnapshot / batched writes"| FS
    SyncA <-->|"SHA-256 upload/download"| Assets
    SyncW <-->|"SHA-256 upload/download (CORS)"| Assets
```

---

## 3. Recommended Firestore Schema (Mapping Room v15)

Firestore documents have a **strict 1 MiB maximum size**. Heavy handwritten pages easily exceed 1 MiB when serialized as a single JSON array (matching the current Room `PageEntity.drawingData`). To prevent write failures and minimize daily write usage, split strokes into append-only **`strokeBatches`**:

```text
users/{uid}/
  folders/{folderId}
    name: string
    path: string
    parentPath: string | null
    updatedAt: timestamp
    deleted: boolean

  notes/{noteId}
    title: string
    folderPath: string
    isInfinite: boolean
    pdfAssetId: string | null
    pdfPageCount: number
    inTrash: boolean
    revision: number
    updatedAt: timestamp
    deleted: boolean

    pages/{pageId}
      pageNumber: number
      paperStyle: number
      canvasColor: number
      backgroundAssetId: string | null
      textDataJson: string
      imageRefs: array<{ id, assetId, x, y, width, height }>
      audioRefs: array<{ id, assetId, durationMs, createdAt }>
      revision: number
      updatedAt: timestamp
      deleted: boolean

      strokeBatches/{batchId}
        strokes: array<StrokeDTO>  (20-30 strokes per batch, ~15-60 KB)
        createdAt: timestamp
        deviceId: string
        isTombstone: boolean
        deletedStrokeIds: array<string>

  assets/{sha256}
    driveFileId: string
    mimeType: string
    sizeBytes: number
    kind: "pdf" | "image" | "audio" | "font"
    createdAt: timestamp
```

### Key Design Decisions
- **Content-addressed assets (`assets/{sha256}`):** Identical images, PDFs, or fonts referenced across notes or devices are uploaded **once** to Google Drive.
- **Stable UUIDs for strokes:** Add an optional `id: String` to `StrokeData` so stroke erasure across Android + Web emits targeted tombstones without rewriting the full page.
- **Soft deletes (`deleted: true`):** Prevents resurrected notes/pages when an offline device reconnects.

---

## 4. Google Drive Scope & OAuth Analysis (`pixel-notes-518723`)

| Aspect | `drive.appdata` (App Data Folder) | `drive.file` (Visible App Folder) |
| :--- | :--- | :--- |
| **User Visibility** | Hidden inside Google Drive app storage | Visible folder (e.g., `PixelNotes/` in Drive) |
| **Verification Friction** | Non-sensitive / lighter review for personal & test apps | Non-sensitive; easy Google verification |
| **Web Client Support** | Supported via Google Identity Services (GIS) | Supported via GIS + direct Drive preview/recovery |
| **Accidental User Deletion** | Safer (hidden from casual cleanup) | User can inspect, download, or manually recover PDFs |
| **CORS Browser Uploads** | Supported (`Authorization: Bearer <token>`) | Supported (`Authorization: Bearer <token>`) |

**Recommendation:**
- Keep **`drive.appdata`** as the default seamless sync container if you want zero clutter in Drive (matching current `CloudSyncManager.kt`), **or** evaluate **`drive.file`** when building the Web Client so users can also browse large PDFs directly.
- Both Android and Web can share the same GCP project **`pixel-notes-518723`** by registering a Web OAuth client origin for the Web Client alongside the existing Android Credential Manager setup.
- **Token Lifecycle:** Firebase Auth handles persistent user identity (`uid`) cleanly; Google Drive calls request/refresh an OAuth access token with Drive scope via Credential Manager (Android) or Google Identity Services `initTokenClient` (Web) only when uploading or fetching missing assets.

---

## 5. Offline-First Conflict Resolution

1. **Appended Strokes (Near-CRDT):** Because strokes go into immutable `strokeBatches/{batchId}` documents, drawing simultaneously on a tablet and web browser merges automatically with zero lost ink.
2. **Erased Strokes:** Recorded as `deletedStrokeIds` tombstones so deletions merge cleanly across devices.
3. **Metadata (Title, Folder, Template, Text):** Last-Write-Wins (LWW) using Firestore server timestamps (`FieldValue.serverTimestamp()`) and monotonic `revision`.
4. **Deleted Notes / Trash:** Soft-deleted with `deleted: true` and pruned periodically during manual storage cleanup.
5. **Local Snapshots Preserved:** Existing `.zip` full backup and `.pxnote` single-note export remain untouched as offline escape hatches.

---

## 6. Firebase Spark Free Tier Quota Validation

Official Cloud Firestore **Spark Plan (Free Tier)** limits (daily quotas reset at midnight PT):

| Metric | Free Spark Limit | Typical Active User Usage | Safety Margin |
| :--- | :--- | :--- | :--- |
| **Stored Data** | **1 GiB** total | ~200 KB–2 MB per text/ink notebook (zero PDFs/audio!) | **500+ rich notebooks** |
| **Document Reads** | **50,000 / day** | ~300–1,500 reads/day with offline cache | **Very high** |
| **Document Writes** | **20,000 / day** | ~100–300 writes/day with stroke batching | **Very high** |
| **Document Deletes** | **20,000 / day** | ~10–100 deletes/day | **Very high** |
| **Network Egress** | **10 GiB / month** | Low (heavy binaries flow via Drive, not Firebase) | **Very high** |

### Why Stroke Batching Matters
- **Without batching (1 write per stroke):** 2,000 strokes/day = 2,000 writes/day (hits Spark limits fast with ~10 heavy users).
- **With batching (flush every 20–25 strokes or 2 seconds idle):** 2,000 strokes/day ≈ **80–100 writes/day** (**20× quota savings**!).

### Cloud Firestore vs Realtime Database (RTDB)
| Feature | Cloud Firestore | Realtime Database |
| :--- | :--- | :--- |
| **Structured Queries & Indexes** | Yes (`folder`, `inTrash`, `updatedAt`) | Limited single-key queries |
| **Offline Persistence (Android + Web)** | Built-in multi-tab IndexedDB & Android cache | Android built-in; limited Web offline |
| **Free Storage** | 1 GiB | 1 GiB |
| **Free Transfer** | 10 GiB / month | 10 GiB / month |
| **Verdict** | **Recommended** | Not recommended for structured notes |

---

## 7. Security Rules & Privacy

Minimal owner-only Firestore Security Rules:

```text
rules_version = '2';
service cloud.firestore {
  match /databases/{database}/documents {
    match /users/{userId}/{document=**} {
      allow read, write: if request.auth != null && request.auth.uid == userId;
    }
  }
}
```

Additional protections:
- Enable **Firebase App Check** (Play Integrity on Android, reCAPTCHA Enterprise on Web) before public rollout.
- Never store Google Drive `client_secret` or OAuth refresh tokens inside Firestore or client binaries.
- Limit asset cache downloads on Web with `Cache-Control` / OPFS and revoke/purge cleanly on `Sign out`.

---

## 8. Phased Migration Roadmap

1. **Phase 1 — Prepare Local Models:** Add stable `id: String` to `StrokeData`, `sha256` hashing utility for local media assets, and an abstract `SyncRepository` interface decoupled from `NotesViewModel`.
2. **Phase 2 — Firebase Auth + Firestore Sync (Android):** Integrate Firebase Auth (Google ID token from existing Credential Manager) and batched `strokeBatches` sync behind a feature flag while keeping Drive `.zip` backup active.
3. **Phase 3 — Drive Content-Addressed Asset Sync:** Upload/download PDFs, images, audio, and custom fonts individually by SHA-256 instead of zipping the entire workspace on every backup.
4. **Phase 4 — Pixel Notes Web Client:** Build a lightweight TypeScript/Canvas (or Compose Multiplatform Web) client reusing the exact same Firestore schema, `strokeBatches` renderer, and Google Drive asset layer.
