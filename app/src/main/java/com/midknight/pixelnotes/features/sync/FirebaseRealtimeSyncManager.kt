package com.midknight.pixelnotes.features.sync

import android.content.Context
import android.util.Log
import com.google.android.gms.tasks.Task
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreSettings
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.PersistentCacheSettings
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.SetOptions
import com.midknight.pixelnotes.data.Converters
import com.midknight.pixelnotes.data.FolderEntity
import com.midknight.pixelnotes.data.Note
import com.midknight.pixelnotes.data.NoteDao
import com.midknight.pixelnotes.data.NoteWithPages
import com.midknight.pixelnotes.data.PageEntity
import com.midknight.pixelnotes.domain.ZipSecurity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID
import java.util.concurrent.atomic.AtomicInteger
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

class FirebaseRealtimeSyncManager(
    private val context: Context,
    private val dao: NoteDao,
    private val onRemoteNoteUpdated: (String) -> Unit = {}
) {
    private val tag = "FirebaseRealtimeSync"
    private val prefs = context.getSharedPreferences("pixel_notes_sync_prefs", Context.MODE_PRIVATE)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val converters = Converters()
    private val driveAssets = DriveAssetRepository(context)
    private val pendingCounter = AtomicInteger(0)

    private val deviceId: String = prefs.getString("device_id", null) ?: run {
        val generated = UUID.randomUUID().toString()
        prefs.edit().putString("device_id", generated).apply()
        generated
    }

    private var notesListener: ListenerRegistration? = null
    private var foldersListener: ListenerRegistration? = null
    private var activeEmail: String? = null
    private var firestoreConfigured = false

    private val _state = MutableStateFlow(
        RealtimeSyncUiState(
            isConfigured = checkConfigured(),
            isSignedIn = currentUid() != null
        )
    )
    val state: StateFlow<RealtimeSyncUiState> = _state.asStateFlow()

    private fun checkConfigured(): Boolean {
        return try {
            val apps = FirebaseApp.getApps(context)
            if (apps.isNotEmpty()) {
                true
            } else {
                FirebaseApp.initializeApp(context) != null
            }
        } catch (_: Throwable) {
            false
        }
    }

    private fun authOrNull(): FirebaseAuth? {
        if (!checkConfigured()) return null
        return try {
            FirebaseAuth.getInstance()
        } catch (_: Throwable) {
            null
        }
    }

    private fun firestoreOrNull(): FirebaseFirestore? {
        if (!checkConfigured()) return null
        return try {
            val db = FirebaseFirestore.getInstance()
            if (!firestoreConfigured) {
                runCatching {
                    val settings = FirebaseFirestoreSettings.Builder()
                        .setLocalCacheSettings(PersistentCacheSettings.newBuilder().build())
                        .build()
                    db.firestoreSettings = settings
                }
                firestoreConfigured = true
            }
            db
        } catch (_: Throwable) {
            null
        }
    }

    fun currentUid(): String? = authOrNull()?.currentUser?.uid

    fun hasActiveSession(): Boolean = currentUid() != null

    suspend fun signInWithGoogleIdToken(idToken: String): Result<String> = withContext(Dispatchers.IO) {
        val auth = authOrNull()
            ?: return@withContext Result.failure(IllegalStateException("Firebase is not configured"))
        if (idToken.isBlank()) {
            return@withContext Result.failure(IllegalArgumentException("Google ID token is empty"))
        }
        try {
            val credential = GoogleAuthProvider.getCredential(idToken, null)
            val result = auth.signInWithCredential(credential).awaitResult()
            val uid = result.user?.uid
                ?: return@withContext Result.failure(IllegalStateException("Firebase user missing"))
            _state.update {
                it.copy(
                    isConfigured = true,
                    isSignedIn = true,
                    status = RealtimeSyncStatus.CONNECTING,
                    errorMessage = null
                )
            }
            Result.success(uid)
        } catch (e: Exception) {
            Log.w(tag, "Firebase sign-in failed", e)
            _state.update {
                it.copy(
                    status = RealtimeSyncStatus.ERROR,
                    errorMessage = e.message ?: "Firebase sign-in failed"
                )
            }
            Result.failure(e)
        }
    }

    fun startListening(email: String) {
        val uid = currentUid() ?: return
        val db = firestoreOrNull() ?: return
        if (activeEmail == email && notesListener != null && foldersListener != null) return

        stopListening()
        activeEmail = email
        _state.update {
            it.copy(
                isConfigured = true,
                isSignedIn = true,
                status = RealtimeSyncStatus.CONNECTING,
                errorMessage = null
            )
        }

        val userDoc = db.collection("users").document(uid)

        foldersListener = userDoc.collection("folders")
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    Log.w(tag, "Folders listener error", error)
                    _state.update {
                        it.copy(
                            status = RealtimeSyncStatus.ERROR,
                            errorMessage = error.message
                        )
                    }
                    return@addSnapshotListener
                }
                val docs = snapshot?.documents ?: return@addSnapshotListener
                scope.launch {
                    applyRemoteFolders(docs.mapNotNull { doc ->
                        val path = doc.getString("path") ?: return@mapNotNull null
                        val name = doc.getString("name") ?: path.substringAfterLast("/")
                        val parent = doc.getString("parentPath")
                        val deleted = doc.getBoolean("deleted") ?: false
                        val remoteDevice = doc.getString("deviceId")
                        RemoteFolderDoc(path, name, parent, deleted, remoteDevice)
                    })
                }
            }

        notesListener = userDoc.collection("notes")
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    Log.w(tag, "Notes listener error", error)
                    _state.update {
                        it.copy(
                            status = RealtimeSyncStatus.ERROR,
                            errorMessage = error.message
                        )
                    }
                    return@addSnapshotListener
                }
                val docs = snapshot?.documents ?: return@addSnapshotListener
                scope.launch {
                    val remoteIds = docs.map { it.id }.toSet()
                    docs.forEach { doc ->
                        applyRemoteNoteDocument(uid, doc.id, doc.data ?: emptyMap())
                    }
                    uploadMissingLocalData(remoteIds)
                    markListenerSynced()
                }
            }
    }

    fun stopListening() {
        notesListener?.remove()
        notesListener = null
        foldersListener?.remove()
        foldersListener = null
        activeEmail = null
    }

    fun signOut() {
        stopListening()
        runCatching { authOrNull()?.signOut() }
        _state.update {
            RealtimeSyncUiState(
                status = RealtimeSyncStatus.OFFLINE_LOCAL,
                isConfigured = checkConfigured(),
                isSignedIn = false
            )
        }
    }

    fun pushFolder(folder: FolderEntity) {
        val uid = currentUid() ?: return
        val db = firestoreOrNull() ?: return
        val docId = SyncPayloadCodec.computeFolderDocId(folder.path)
        scope.launch {
            runTrackedOperation {
                val payload = mapOf(
                    "path" to folder.path,
                    "name" to folder.name,
                    "parentPath" to folder.parentPath,
                    "deleted" to false,
                    "updatedAt" to System.currentTimeMillis(),
                    "deviceId" to deviceId
                )
                db.collection("users")
                    .document(uid)
                    .collection("folders")
                    .document(docId)
                    .set(payload, SetOptions.merge())
                    .awaitResult()
            }
        }
    }

    fun pushFolderDeleted(path: String) {
        val uid = currentUid() ?: return
        val db = firestoreOrNull() ?: return
        val docId = SyncPayloadCodec.computeFolderDocId(path)
        scope.launch {
            runTrackedOperation {
                val payload = mapOf(
                    "path" to path,
                    "deleted" to true,
                    "updatedAt" to System.currentTimeMillis(),
                    "deviceId" to deviceId
                )
                db.collection("users")
                    .document(uid)
                    .collection("folders")
                    .document(docId)
                    .set(payload, SetOptions.merge())
                    .awaitResult()
            }
        }
    }

    fun pushNoteDeleted(syncId: String) {
        val uid = currentUid() ?: return
        val db = firestoreOrNull() ?: return
        if (syncId.isBlank()) return
        scope.launch {
            runTrackedOperation {
                val payload = mapOf(
                    "syncId" to syncId,
                    "deleted" to true,
                    "updatedAt" to System.currentTimeMillis(),
                    "deviceId" to deviceId
                )
                db.collection("users")
                    .document(uid)
                    .collection("notes")
                    .document(syncId)
                    .set(payload, SetOptions.merge())
                    .awaitResult()
            }
        }
    }

    fun pushNote(noteWithPages: NoteWithPages, email: String?) {
        val uid = currentUid() ?: return
        val db = firestoreOrNull() ?: return
        val note = noteWithPages.note
        if (note.syncId.isBlank()) return

        scope.launch {
            runTrackedOperation {
                val effectiveEmail = email ?: activeEmail
                val assetRefs = mutableMapOf<String, Map<String, Any>>()

                if (!effectiveEmail.isNullOrBlank()) {
                    note.pdfPath?.let { pdfPath ->
                        val file = File(pdfPath)
                        if (file.exists()) {
                            driveAssets.uploadAssetIfMissing(effectiveEmail, file, "pdf")?.let { ref ->
                                assetRefs[file.name] = ref.toMap()
                            }
                        }
                    }
                    noteWithPages.pages.forEach { page ->
                        page.imageData.forEach { img ->
                            val fileName = extractMediaFileName(img.uri, "inserted_images")
                            if (fileName != null && !assetRefs.containsKey(fileName)) {
                                val file = File(context.filesDir, "inserted_images/$fileName")
                                if (file.exists()) {
                                    driveAssets.uploadAssetIfMissing(effectiveEmail, file, "image")?.let { ref ->
                                        assetRefs[fileName] = ref.toMap()
                                    }
                                }
                            }
                        }
                        page.audioData.forEach { audio ->
                            val fileName = extractMediaFileName(audio.uri, "audio_notes")
                            if (fileName != null && !assetRefs.containsKey(fileName)) {
                                val file = File(context.filesDir, "audio_notes/$fileName")
                                if (file.exists()) {
                                    driveAssets.uploadAssetIfMissing(effectiveEmail, file, "audio")?.let { ref ->
                                        assetRefs[fileName] = ref.toMap()
                                    }
                                }
                            }
                        }
                    }
                }

                val noteRef = db.collection("users")
                    .document(uid)
                    .collection("notes")
                    .document(note.syncId)

                val existingPagesSnapshot = noteRef.collection("pages").get().awaitResult()
                val batch = db.batch()
                val notePayload = mapOf(
                    "syncId" to note.syncId,
                    "title" to note.title,
                    "content" to note.content,
                    "date" to note.date,
                    "folder" to note.folder,
                    "inTrash" to note.inTrash,
                    "isInfinite" to note.isInfinite,
                    "updatedAt" to note.updatedAt,
                    "pdfFileName" to note.pdfPath?.let { File(it).name },
                    "pdfPageCount" to note.pdfPageCount,
                    "pageCount" to noteWithPages.pages.size,
                    "assets" to assetRefs,
                    "deleted" to false,
                    "deviceId" to deviceId
                )
                batch.set(noteRef, notePayload, SetOptions.merge())

                val keepPageDocIds = mutableSetOf<String>()
                for (page in noteWithPages.pages) {
                    val pageDocId = page.pageNumber.toString()
                    keepPageDocIds.add(pageDocId)
                    val pageRef = noteRef.collection("pages").document(pageDocId)
                    val chunks = SyncPayloadCodec.chunkStrokes(page.drawingData)
                    val pagePayload = mapOf(
                        "pageNumber" to page.pageNumber,
                        "paperStyle" to page.paperStyle,
                        "canvasColor" to page.canvasColor,
                        "backgroundUri" to page.backgroundUri?.let { normalizeBackgroundUriForSync(it, note.pdfPath) },
                        "textDataJson" to converters.fromTextList(page.textData),
                        "imageDataJson" to converters.fromImageList(page.imageData),
                        "audioDataJson" to converters.fromAudioList(page.audioData),
                        "chunkCount" to chunks.size,
                        "updatedAt" to note.updatedAt
                    )
                    batch.set(pageRef, pagePayload, SetOptions.merge())

                    val existingChunks = pageRef.collection("strokeChunks").get().awaitResult()
                    chunks.forEachIndexed { idx, chunkJson ->
                        batch.set(
                            pageRef.collection("strokeChunks").document(idx.toString()),
                            mapOf("index" to idx, "json" to chunkJson)
                        )
                    }
                    existingChunks.documents.forEach { doc ->
                        val docIndex = doc.id.toIntOrNull()
                        if (docIndex == null || docIndex >= chunks.size) {
                            batch.delete(doc.reference)
                        }
                    }
                }

                existingPagesSnapshot.documents.forEach { doc ->
                    if (doc.id !in keepPageDocIds) {
                        batch.delete(doc.reference)
                    }
                }

                batch.commit().awaitResult()
            }
        }
    }

    suspend fun syncAllNow(email: String) = withContext(Dispatchers.IO) {
        val uid = currentUid() ?: return@withContext
        val db = firestoreOrNull() ?: return@withContext
        runTrackedOperation {
            val localFolders = dao.getAllFoldersSync()
            localFolders.forEach { folder ->
                val docId = SyncPayloadCodec.computeFolderDocId(folder.path)
                db.collection("users").document(uid).collection("folders").document(docId)
                    .set(
                        mapOf(
                            "path" to folder.path,
                            "name" to folder.name,
                            "parentPath" to folder.parentPath,
                            "deleted" to false,
                            "updatedAt" to System.currentTimeMillis(),
                            "deviceId" to deviceId
                        ),
                        SetOptions.merge()
                    ).awaitResult()
            }
            val remoteNotesSnap = db.collection("users").document(uid).collection("notes").get().awaitResult()
            remoteNotesSnap.documents.forEach { doc ->
                applyRemoteNoteDocument(uid, doc.id, doc.data ?: emptyMap())
            }
            val remoteIds = remoteNotesSnap.documents.map { it.id }.toSet()
            uploadMissingLocalData(remoteIds)
        }
    }

    private suspend fun applyRemoteFolders(remoteFolders: List<RemoteFolderDoc>) {
        val localFolders = dao.getAllFoldersSync().associateBy { it.path }
        remoteFolders.forEach { remote ->
            if (remote.deviceId == deviceId) return@forEach
            if (remote.deleted) {
                if (localFolders.containsKey(remote.path)) {
                    dao.deleteFolderCascade(remote.path)
                }
            } else if (!localFolders.containsKey(remote.path)) {
                dao.insertFolder(
                    FolderEntity(
                        path = remote.path,
                        name = remote.name,
                        parentPath = remote.parentPath
                    )
                )
            }
        }
    }

    private suspend fun uploadMissingLocalData(remoteNoteIds: Set<String>) {
        val localNotes = dao.getNotesWithPagesSync()
        val email = activeEmail
        localNotes.forEach { noteWP ->
            if (noteWP.note.syncId !in remoteNoteIds) {
                pushNote(noteWP, email)
            }
        }
    }

    @Suppress("UNCHECKED_CAST")
    private suspend fun applyRemoteNoteDocument(
        uid: String,
        syncId: String,
        data: Map<String, Any>
    ) {
        val db = firestoreOrNull() ?: return
        val remoteUpdatedAt = (data["updatedAt"] as? Number)?.toLong() ?: 0L
        val remoteDeviceId = data["deviceId"] as? String
        val deleted = data["deleted"] as? Boolean ?: false

        val localNote = dao.getNoteBySyncId(syncId)
        if (deleted) {
            if (localNote != null && remoteDeviceId != deviceId) {
                dao.deletePagesByNoteId(localNote.id)
                dao.deleteNote(localNote)
            }
            return
        }

        if (localNote != null && !SyncPayloadCodec.shouldApplyRemoteNote(
                localUpdatedAt = localNote.updatedAt,
                remoteUpdatedAt = remoteUpdatedAt,
                remoteDeviceId = remoteDeviceId,
                localDeviceId = deviceId
            )
        ) {
            return
        }

        val email = activeEmail
        val assetsMap = data["assets"] as? Map<String, Map<String, Any>> ?: emptyMap()
        if (!email.isNullOrBlank() && assetsMap.isNotEmpty()) {
            assetsMap.values.forEach { refMap ->
                val sha = refMap["sha256"] as? String ?: return@forEach
                val fileName = refMap["fileName"] as? String ?: return@forEach
                val kind = refMap["kind"] as? String ?: "image"
                driveAssets.ensureAssetDownloaded(email, sha, fileName, kind)
            }
        }

        val pdfFileName = data["pdfFileName"] as? String
        val resolvedPdfPath = pdfFileName?.let {
            val safeName = ZipSecurity.sanitizeFileName(it, "document.pdf")
            File(File(context.filesDir, "imported_pdfs"), safeName).absolutePath
        }

        val noteEntity = Note(
            id = localNote?.id ?: 0,
            title = data["title"] as? String ?: "Untitled",
            content = data["content"] as? String ?: "",
            date = data["date"] as? String ?: "",
            folder = data["folder"] as? String ?: "General",
            inTrash = data["inTrash"] as? Boolean ?: false,
            isInfinite = data["isInfinite"] as? Boolean ?: false,
            updatedAt = remoteUpdatedAt,
            pdfPath = resolvedPdfPath,
            pdfPageCount = (data["pdfPageCount"] as? Number)?.toInt() ?: 0,
            syncId = syncId
        )

        val noteId = if (localNote == null) {
            dao.insertNote(noteEntity).toInt()
        } else {
            dao.updateNote(noteEntity)
            localNote.id
        }

        val pagesSnap = db.collection("users")
            .document(uid)
            .collection("notes")
            .document(syncId)
            .collection("pages")
            .orderBy("pageNumber", Query.Direction.ASCENDING)
            .get()
            .awaitResult()

        val pages = pagesSnap.documents.map { pageDoc ->
            val pData = pageDoc.data ?: emptyMap()
            val pageNumber = (pData["pageNumber"] as? Number)?.toInt() ?: 0
            val chunksSnap = pageDoc.reference.collection("strokeChunks")
                .orderBy("index", Query.Direction.ASCENDING)
                .get()
                .awaitResult()
            val chunkStrings = chunksSnap.documents.mapNotNull { it.getString("json") }
            val strokes = SyncPayloadCodec.mergeStrokeChunks(chunkStrings)
            val texts = converters.toTextList(pData["textDataJson"] as? String ?: "[]")
            val images = converters.toImageList(pData["imageDataJson"] as? String ?: "[]")
            val audios = converters.toAudioList(pData["audioDataJson"] as? String ?: "[]").map { audio ->
                val audioName = ZipSecurity.sanitizeFileName(File(audio.uri).name, "audio.m4a")
                val localAudioPath = File(File(context.filesDir, "audio_notes"), audioName).absolutePath
                audio.copy(uri = localAudioPath)
            }
            val rawBg = pData["backgroundUri"] as? String
            val resolvedBg = resolveSyncedBackgroundUri(rawBg, resolvedPdfPath)
            PageEntity(
                pageId = 0,
                noteId = noteId,
                pageNumber = pageNumber,
                drawingData = strokes,
                textData = texts,
                imageData = images,
                audioData = audios,
                backgroundUri = resolvedBg,
                paperStyle = (pData["paperStyle"] as? Number)?.toInt() ?: 0,
                canvasColor = (pData["canvasColor"] as? Number)?.toInt() ?: -1
            )
        }

        dao.updatePagesAtomic(noteId, pages)
        onRemoteNoteUpdated(syncId)
    }

    private fun normalizeBackgroundUriForSync(uri: String, pdfPath: String?): String {
        if (pdfPath != null && uri.contains("?pdfPage=")) {
            val pageIdx = uri.substringAfter("?pdfPage=")
            val safeName = ZipSecurity.sanitizeFileName(File(pdfPath).name, "document.pdf")
            return "pdf://$safeName?pdfPage=$pageIdx"
        }
        if (uri.contains("inserted_images/")) {
            val safeName = ZipSecurity.sanitizeFileName(uri.substringAfterLast("/"), "image.jpg")
            return "internal://$safeName"
        }
        return uri
    }

    private fun resolveSyncedBackgroundUri(rawBg: String?, resolvedPdfPath: String?): String? {
        if (rawBg == null) return null
        if (rawBg.startsWith("pdf://") && resolvedPdfPath != null) {
            val suffix = if (rawBg.contains("?pdfPage=")) "?pdfPage=" + rawBg.substringAfter("?pdfPage=") else ""
            return resolvedPdfPath + suffix
        }
        if (rawBg.startsWith("internal://")) {
            val safeName = ZipSecurity.sanitizeFileName(rawBg.removePrefix("internal://"), "image.jpg")
            return File(File(context.filesDir, "inserted_images"), safeName).absolutePath
        }
        return rawBg
    }

    private fun extractMediaFileName(uri: String, dirName: String): String? {
        if (uri.startsWith("internal://")) {
            return ZipSecurity.sanitizeFileName(uri.removePrefix("internal://"), "asset.bin")
        }
        if (uri.contains("$dirName/")) {
            return ZipSecurity.sanitizeFileName(uri.substringAfterLast("/"), "asset.bin")
        }
        val f = File(uri)
        return if (f.exists()) ZipSecurity.sanitizeFileName(f.name, "asset.bin") else null
    }

    private fun SyncAssetRef.toMap(): Map<String, Any> = mapOf(
        "sha256" to sha256,
        "fileName" to fileName,
        "kind" to kind,
        "mimeType" to mimeType,
        "sizeBytes" to sizeBytes
    )

    private suspend fun runTrackedOperation(block: suspend () -> Unit) {
        val count = pendingCounter.incrementAndGet()
        _state.update {
            it.copy(
                status = RealtimeSyncStatus.SYNCING,
                pendingOperations = count,
                errorMessage = null
            )
        }
        try {
            block()
            markSynced()
        } catch (e: Exception) {
            Log.w(tag, "Sync operation failed", e)
            val remaining = pendingCounter.updateAndGet { (it - 1).coerceAtLeast(0) }
            _state.update {
                it.copy(
                    status = RealtimeSyncStatus.ERROR,
                    pendingOperations = remaining,
                    errorMessage = e.message ?: "Sync failed"
                )
            }
        }
    }

    private fun markListenerSynced() {
        val remaining = pendingCounter.get().coerceAtLeast(0)
        _state.update {
            it.copy(
                status = if (remaining > 0) RealtimeSyncStatus.SYNCING else RealtimeSyncStatus.SYNCED,
                pendingOperations = remaining,
                lastSyncedAtMs = System.currentTimeMillis(),
                errorMessage = null
            )
        }
    }

    private fun markSynced() {
        val remaining = pendingCounter.updateAndGet { (it - 1).coerceAtLeast(0) }
        _state.update {
            it.copy(
                status = if (remaining > 0) RealtimeSyncStatus.SYNCING else RealtimeSyncStatus.SYNCED,
                pendingOperations = remaining,
                lastSyncedAtMs = System.currentTimeMillis(),
                errorMessage = null
            )
        }
    }

    private data class RemoteFolderDoc(
        val path: String,
        val name: String,
        val parentPath: String?,
        val deleted: Boolean,
        val deviceId: String?
    )

    private suspend fun <T> Task<T>.awaitResult(): T = suspendCancellableCoroutine { cont ->
        addOnSuccessListener { result ->
            if (cont.isActive) cont.resume(result)
        }
        addOnFailureListener { error ->
            if (cont.isActive) cont.resumeWithException(error)
        }
        addOnCanceledListener {
            if (cont.isActive) cont.cancel()
        }
    }
}
