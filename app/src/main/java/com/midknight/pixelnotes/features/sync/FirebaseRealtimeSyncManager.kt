package com.midknight.pixelnotes.features.sync

import android.content.Context
import android.content.Intent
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
import com.midknight.pixelnotes.data.CustomFont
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
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.io.File
import java.util.UUID
import java.util.concurrent.atomic.AtomicInteger
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

class FirebaseRealtimeSyncManager(
    private val context: Context,
    private val dao: NoteDao,
    private val onRemoteNoteUpdated: (String) -> Unit = {},
    private val onDriveAuthRequired: (Intent) -> Unit = {},
    private val outboxStore: SyncOutboxStore = SyncOutboxStore(context),
    private val backgroundScheduler: SyncBackgroundScheduler = WorkManagerSyncScheduler(context)
) {
    private val tag = "FirebaseRealtimeSync"
    private val prefs = context.getSharedPreferences("pixel_notes_sync_prefs", Context.MODE_PRIVATE)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val converters = Converters()
    private var lastDriveConsentIntent: Intent? = null
    private val pendingCounter = AtomicInteger(0)

    private val _state = MutableStateFlow(
        RealtimeSyncUiState(
            isConfigured = checkConfigured(),
            isSignedIn = currentUid() != null,
            queuedOperations = outboxStore.count()
        )
    )
    val state: StateFlow<RealtimeSyncUiState> = _state.asStateFlow()

    private val driveAssets = DriveAssetRepository(
        context = context,
        onAuthRequired = { intent ->
            lastDriveConsentIntent = intent
            _state.update {
                it.copy(
                    driveMediaStatus = DriveMediaStatus.NEEDS_CONSENT,
                    hasPendingDriveConsent = true
                )
            }
            onDriveAuthRequired(intent)
        },
        onDriveConnected = {
            lastDriveConsentIntent = null
            _state.update {
                it.copy(
                    driveMediaStatus = DriveMediaStatus.CONNECTED,
                    hasPendingDriveConsent = false
                )
            }
        }
    )

    private val deviceId: String = prefs.getString("device_id", null) ?: run {
        val generated = UUID.randomUUID().toString()
        prefs.edit().putString("device_id", generated).apply()
        generated
    }

    private var notesListener: ListenerRegistration? = null
    private var foldersListener: ListenerRegistration? = null
    private var fontsListener: ListenerRegistration? = null
    private var activeEmail: String? = null
    private var firestoreConfigured = false

    init {
        scope.launch {
            SyncOutboxStore.outboxChangedSignal.collect {
                _state.update { it.copy(queuedOperations = outboxStore.count()) }
            }
        }
    }

    fun getPendingDriveConsentIntent(): Intent? = lastDriveConsentIntent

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
        if (activeEmail == email && notesListener != null && foldersListener != null && fontsListener != null) return

        stopListening()
        activeEmail = email
        _state.update {
            it.copy(
                isConfigured = true,
                isSignedIn = true,
                status = RealtimeSyncStatus.CONNECTING,
                queuedOperations = outboxStore.count(),
                errorMessage = null
            )
        }

        backgroundScheduler.schedulePeriodic()
        if (outboxStore.count() > 0) {
            backgroundScheduler.enqueueFlush()
            scope.launch {
                flushPendingOutbox(email, includeRemoteReconcile = false)
            }
        }

        probeDriveMediaAccess(email)

        val userDoc = db.collection("users").document(uid)

        fontsListener = userDoc.collection("fonts")
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    Log.w(tag, "Fonts listener error", error)
                    return@addSnapshotListener
                }
                val docs = snapshot?.documents ?: return@addSnapshotListener
                scope.launch {
                    applyRemoteFonts(
                        email = email,
                        remoteFonts = docs.mapNotNull { doc ->
                            val name = doc.getString("name") ?: return@mapNotNull null
                            val fileName = doc.getString("fileName") ?: return@mapNotNull null
                            val sha256 = doc.getString("sha256") ?: ""
                            val deleted = doc.getBoolean("deleted") ?: false
                            val remoteDevice = doc.getString("deviceId")
                            RemoteFontDoc(name, fileName, sha256, deleted, remoteDevice)
                        }
                    )
                }
            }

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
                        applyRemoteNoteDocument(uid, doc.id, doc.data ?: emptyMap(), email)
                    }
                    uploadMissingLocalData(remoteIds, email)
                    markListenerSynced()
                }
            }
    }

    fun probeDriveMediaAccess(email: String) {
        if (email.isBlank()) return
        scope.launch {
            driveAssets.verifyHiddenStorageAccess(email)
        }
    }

    fun onDriveConsentGranted(email: String) {
        lastDriveConsentIntent = null
        _state.update {
            it.copy(
                driveMediaStatus = DriveMediaStatus.CONNECTED,
                hasPendingDriveConsent = false
            )
        }
        scope.launch {
            val summary = flushPendingOutbox(email, includeRemoteReconcile = true)
            if (summary.retryableFailureCount > 0) {
                backgroundScheduler.enqueueFlush()
            }
        }
    }

    fun stopListening() {
        notesListener?.remove()
        notesListener = null
        foldersListener?.remove()
        foldersListener = null
        fontsListener?.remove()
        fontsListener = null
        activeEmail = null
    }

    fun signOut() {
        stopListening()
        backgroundScheduler.cancelAll()
        outboxStore.clear()
        lastDriveConsentIntent = null
        runCatching { authOrNull()?.signOut() }
        _state.update {
            RealtimeSyncUiState(
                status = RealtimeSyncStatus.OFFLINE_LOCAL,
                isConfigured = checkConfigured(),
                isSignedIn = false,
                driveMediaStatus = DriveMediaStatus.UNKNOWN,
                hasPendingDriveConsent = false,
                queuedOperations = 0
            )
        }
    }

    fun pushCustomFont(font: CustomFont, email: String?) {
        val uid = currentUid() ?: return
        val db = firestoreOrNull() ?: return
        val entry = outboxStore.enqueue(SyncOutboxOpType.FONT_UPSERT, font.name)
        scope.launch {
            runTrackedOutcome {
                pushCustomFontInternal(uid, db, font, email ?: activeEmail, entry.enqueuedAtMs, scheduleOnFailure = true)
            }
        }
    }

    fun pushCustomFontDeleted(fontName: String) {
        val uid = currentUid() ?: return
        val db = firestoreOrNull() ?: return
        val entry = outboxStore.enqueue(SyncOutboxOpType.FONT_DELETE, fontName)
        scope.launch {
            runTrackedOutcome {
                pushCustomFontDeletedInternal(uid, db, fontName, entry.enqueuedAtMs, scheduleOnFailure = true)
            }
        }
    }

    suspend fun purgeAllCloudData(email: String?): Result<Unit> = withContext(Dispatchers.IO) {
        val uid = currentUid()
        val db = firestoreOrNull()
        try {
            if (uid != null && db != null) {
                val userDoc = db.collection("users").document(uid)
                val notesSnap = userDoc.collection("notes").get().awaitResult()
                notesSnap.documents.forEach { noteDoc ->
                    val pagesSnap = noteDoc.reference.collection("pages").get().awaitResult()
                    pagesSnap.documents.forEach { pageDoc ->
                        val chunksSnap = pageDoc.reference.collection("strokeChunks").get().awaitResult()
                        chunksSnap.documents.forEach { chunkDoc ->
                            chunkDoc.reference.delete().awaitResult()
                        }
                        pageDoc.reference.delete().awaitResult()
                    }
                    noteDoc.reference.delete().awaitResult()
                }
                val foldersSnap = userDoc.collection("folders").get().awaitResult()
                foldersSnap.documents.forEach { it.reference.delete().awaitResult() }
                val fontsSnap = userDoc.collection("fonts").get().awaitResult()
                fontsSnap.documents.forEach { it.reference.delete().awaitResult() }
            }
            val effectiveEmail = email ?: activeEmail
            if (!effectiveEmail.isNullOrBlank()) {
                driveAssets.purgeHiddenAssets(effectiveEmail)
            }
            outboxStore.clear()
            Result.success(Unit)
        } catch (e: Exception) {
            Log.w(tag, "Cloud purge failed", e)
            Result.failure(e)
        }
    }

    fun pushFolder(folder: FolderEntity) {
        val uid = currentUid() ?: return
        val db = firestoreOrNull() ?: return
        val entry = outboxStore.enqueue(SyncOutboxOpType.FOLDER_UPSERT, folder.path)
        scope.launch {
            runTrackedOutcome {
                pushFolderInternal(uid, db, folder, entry.enqueuedAtMs, scheduleOnFailure = true)
            }
        }
    }

    fun pushFolderDeleted(path: String) {
        val uid = currentUid() ?: return
        val db = firestoreOrNull() ?: return
        val entry = outboxStore.enqueue(SyncOutboxOpType.FOLDER_DELETE, path)
        scope.launch {
            runTrackedOutcome {
                pushFolderDeletedInternal(uid, db, path, entry.enqueuedAtMs, scheduleOnFailure = true)
            }
        }
    }

    fun pushNoteDeleted(syncId: String) {
        val uid = currentUid() ?: return
        val db = firestoreOrNull() ?: return
        if (syncId.isBlank()) return
        val entry = outboxStore.enqueue(SyncOutboxOpType.NOTE_DELETE, syncId)
        scope.launch {
            runTrackedOutcome {
                pushNoteDeletedInternal(uid, db, syncId, entry.enqueuedAtMs, scheduleOnFailure = true)
            }
        }
    }

    fun pushNote(noteWithPages: NoteWithPages, email: String?) {
        val uid = currentUid() ?: return
        val db = firestoreOrNull() ?: return
        val note = noteWithPages.note
        if (note.syncId.isBlank()) return
        val entry = outboxStore.enqueue(SyncOutboxOpType.NOTE_UPSERT, note.syncId)
        scope.launch {
            runTrackedOutcome {
                pushNoteInternal(
                    uid = uid,
                    db = db,
                    noteWithPages = noteWithPages,
                    email = email ?: activeEmail,
                    expectedEnqueuedAtMs = entry.enqueuedAtMs,
                    scheduleOnFailure = true
                )
            }
        }
    }

    suspend fun syncAllNow(email: String) = withContext(Dispatchers.IO) {
        flushPendingOutbox(email, includeRemoteReconcile = true)
    }

    suspend fun flushPendingOutbox(
        email: String,
        includeRemoteReconcile: Boolean = false
    ): OutboxFlushSummary = withContext(Dispatchers.IO) {
        val uid = currentUid() ?: return@withContext OutboxFlushSummary(remainingCount = outboxStore.count())
        val db = firestoreOrNull() ?: return@withContext OutboxFlushSummary(remainingCount = outboxStore.count())
        SyncFlushCoordinator.flushMutex.withLock {
            flushPendingOutboxLocked(uid, db, email, includeRemoteReconcile)
        }
    }

    private suspend fun flushPendingOutboxLocked(
        uid: String,
        db: FirebaseFirestore,
        email: String,
        includeRemoteReconcile: Boolean
    ): OutboxFlushSummary {
        val count = pendingCounter.incrementAndGet()
        _state.update {
            it.copy(
                status = RealtimeSyncStatus.SYNCING,
                pendingOperations = count,
                queuedOperations = outboxStore.count(),
                errorMessage = null
            )
        }

        var completedCount = 0
        var retryableFailureCount = 0
        var needsDriveConsent = false

        val entries = outboxStore.getAll()
        for (entry in entries) {
            val outcome = when (entry.type) {
                SyncOutboxOpType.NOTE_UPSERT -> {
                    val noteWP = dao.getNoteWithPagesBySyncId(entry.entityKey)
                    if (noteWP == null) {
                        outboxStore.remove(entry.type, entry.entityKey)
                        SinglePushOutcome.COMPLETED
                    } else {
                        pushNoteInternal(uid, db, noteWP, email, entry.enqueuedAtMs, scheduleOnFailure = false)
                    }
                }
                SyncOutboxOpType.NOTE_DELETE -> {
                    pushNoteDeletedInternal(uid, db, entry.entityKey, entry.enqueuedAtMs, scheduleOnFailure = false)
                }
                SyncOutboxOpType.FOLDER_UPSERT -> {
                    val folder = dao.getAllFoldersSync().find { it.path == entry.entityKey }
                    if (folder == null) {
                        outboxStore.remove(entry.type, entry.entityKey)
                        SinglePushOutcome.COMPLETED
                    } else {
                        pushFolderInternal(uid, db, folder, entry.enqueuedAtMs, scheduleOnFailure = false)
                    }
                }
                SyncOutboxOpType.FOLDER_DELETE -> {
                    pushFolderDeletedInternal(uid, db, entry.entityKey, entry.enqueuedAtMs, scheduleOnFailure = false)
                }
                SyncOutboxOpType.FONT_UPSERT -> {
                    val font = dao.getAllCustomFontsSync().find { it.name == entry.entityKey }
                    if (font == null) {
                        outboxStore.remove(entry.type, entry.entityKey)
                        SinglePushOutcome.COMPLETED
                    } else {
                        pushCustomFontInternal(uid, db, font, email, entry.enqueuedAtMs, scheduleOnFailure = false)
                    }
                }
                SyncOutboxOpType.FONT_DELETE -> {
                    pushCustomFontDeletedInternal(uid, db, entry.entityKey, entry.enqueuedAtMs, scheduleOnFailure = false)
                }
            }
            when (outcome) {
                SinglePushOutcome.COMPLETED -> completedCount += 1
                SinglePushOutcome.NEEDS_CONSENT -> needsDriveConsent = true
                SinglePushOutcome.RETRYABLE_FAILURE -> retryableFailureCount += 1
            }
        }

        if (includeRemoteReconcile) {
            try {
                reconcileRemoteLocked(uid, db, email)
            } catch (e: Exception) {
                Log.w(tag, "Remote reconcile failed", e)
                retryableFailureCount += 1
            }
        }

        val remainingPending = pendingCounter.updateAndGet { (it - 1).coerceAtLeast(0) }
        val remainingQueued = outboxStore.count()
        _state.update {
            it.copy(
                status = when {
                    remainingPending > 0 -> RealtimeSyncStatus.SYNCING
                    retryableFailureCount > 0 -> RealtimeSyncStatus.ERROR
                    else -> RealtimeSyncStatus.SYNCED
                },
                pendingOperations = remainingPending,
                queuedOperations = remainingQueued,
                lastSyncedAtMs = if (retryableFailureCount == 0) System.currentTimeMillis() else it.lastSyncedAtMs,
                errorMessage = if (retryableFailureCount > 0) "Pending changes queued for retry" else null
            )
        }

        return OutboxFlushSummary(
            completedCount = completedCount,
            retryableFailureCount = retryableFailureCount,
            needsDriveConsent = needsDriveConsent,
            remainingCount = remainingQueued
        )
    }

    private suspend fun reconcileRemoteLocked(uid: String, db: FirebaseFirestore, email: String) {
        val userDoc = db.collection("users").document(uid)
        val localFolders = dao.getAllFoldersSync()
        localFolders.forEach { folder ->
            val docId = SyncPayloadCodec.computeFolderDocId(folder.path)
            userDoc.collection("folders").document(docId)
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
        val remoteFontsSnap = userDoc.collection("fonts").get().awaitResult()
        applyRemoteFonts(
            email = email,
            remoteFonts = remoteFontsSnap.documents.mapNotNull { doc ->
                val name = doc.getString("name") ?: return@mapNotNull null
                val fileName = doc.getString("fileName") ?: return@mapNotNull null
                val sha256 = doc.getString("sha256") ?: ""
                val deleted = doc.getBoolean("deleted") ?: false
                val remoteDevice = doc.getString("deviceId")
                RemoteFontDoc(name, fileName, sha256, deleted, remoteDevice)
            }
        )
        val remoteFoldersSnap = userDoc.collection("folders").get().awaitResult()
        applyRemoteFolders(remoteFoldersSnap.documents.mapNotNull { doc ->
            val path = doc.getString("path") ?: return@mapNotNull null
            val name = doc.getString("name") ?: path.substringAfterLast("/")
            val parent = doc.getString("parentPath")
            val deleted = doc.getBoolean("deleted") ?: false
            val remoteDevice = doc.getString("deviceId")
            RemoteFolderDoc(path, name, parent, deleted, remoteDevice)
        })
        val remoteNotesSnap = userDoc.collection("notes").get().awaitResult()
        remoteNotesSnap.documents.forEach { doc ->
            applyRemoteNoteDocument(uid, doc.id, doc.data ?: emptyMap(), email)
        }
        val remoteIds = remoteNotesSnap.documents.map { it.id }.toSet()
        uploadMissingLocalData(remoteIds, email)
    }

    private suspend fun pushCustomFontInternal(
        uid: String,
        db: FirebaseFirestore,
        font: CustomFont,
        email: String?,
        expectedEnqueuedAtMs: Long,
        scheduleOnFailure: Boolean
    ): SinglePushOutcome {
        return try {
            val docId = SyncPayloadCodec.computeFolderDocId(font.name)
            val fontFile = File(File(context.filesDir, "custom_fonts"), font.fileName)
            var sha256 = ""
            var needsConsent = false
            var retryableError: String? = null
            if (!email.isNullOrBlank() && fontFile.exists()) {
                when (val outcome = driveAssets.uploadAssetIfMissingWithOutcome(email, fontFile, "font")) {
                    is DriveAssetUploadOutcome.Success -> sha256 = outcome.ref.sha256
                    is DriveAssetUploadOutcome.NeedsConsent -> needsConsent = true
                    is DriveAssetUploadOutcome.RetryableError -> retryableError = outcome.message
                    DriveAssetUploadOutcome.MissingLocalFile -> Unit
                }
            }
            val payload = mutableMapOf<String, Any>(
                "name" to font.name,
                "fileName" to font.fileName,
                "deleted" to false,
                "updatedAt" to System.currentTimeMillis(),
                "deviceId" to deviceId
            )
            if (sha256.isNotBlank()) {
                payload["sha256"] = sha256
            }
            db.collection("users").document(uid).collection("fonts").document(docId)
                .set(payload, SetOptions.merge()).awaitResult()
            when {
                retryableError != null -> {
                    outboxStore.recordFailure(SyncOutboxOpType.FONT_UPSERT, font.name, retryableError)
                    if (scheduleOnFailure) backgroundScheduler.enqueueFlush()
                    SinglePushOutcome.RETRYABLE_FAILURE
                }
                needsConsent -> SinglePushOutcome.NEEDS_CONSENT
                else -> {
                    outboxStore.markCompletedIfUnchanged(SyncOutboxOpType.FONT_UPSERT, font.name, expectedEnqueuedAtMs)
                    SinglePushOutcome.COMPLETED
                }
            }
        } catch (e: Exception) {
            Log.w(tag, "Font push failed for ${font.name}", e)
            outboxStore.recordFailure(SyncOutboxOpType.FONT_UPSERT, font.name, e.message)
            if (scheduleOnFailure) backgroundScheduler.enqueueFlush()
            SinglePushOutcome.RETRYABLE_FAILURE
        }
    }

    private suspend fun pushCustomFontDeletedInternal(
        uid: String,
        db: FirebaseFirestore,
        fontName: String,
        expectedEnqueuedAtMs: Long,
        scheduleOnFailure: Boolean
    ): SinglePushOutcome {
        return try {
            val docId = SyncPayloadCodec.computeFolderDocId(fontName)
            val payload = mapOf(
                "name" to fontName,
                "deleted" to true,
                "updatedAt" to System.currentTimeMillis(),
                "deviceId" to deviceId
            )
            db.collection("users").document(uid).collection("fonts").document(docId)
                .set(payload, SetOptions.merge()).awaitResult()
            outboxStore.markCompletedIfUnchanged(SyncOutboxOpType.FONT_DELETE, fontName, expectedEnqueuedAtMs)
            SinglePushOutcome.COMPLETED
        } catch (e: Exception) {
            Log.w(tag, "Font delete push failed for $fontName", e)
            outboxStore.recordFailure(SyncOutboxOpType.FONT_DELETE, fontName, e.message)
            if (scheduleOnFailure) backgroundScheduler.enqueueFlush()
            SinglePushOutcome.RETRYABLE_FAILURE
        }
    }

    private suspend fun pushFolderInternal(
        uid: String,
        db: FirebaseFirestore,
        folder: FolderEntity,
        expectedEnqueuedAtMs: Long,
        scheduleOnFailure: Boolean
    ): SinglePushOutcome {
        return try {
            val docId = SyncPayloadCodec.computeFolderDocId(folder.path)
            val payload = mapOf(
                "path" to folder.path,
                "name" to folder.name,
                "parentPath" to folder.parentPath,
                "deleted" to false,
                "updatedAt" to System.currentTimeMillis(),
                "deviceId" to deviceId
            )
            db.collection("users").document(uid).collection("folders").document(docId)
                .set(payload, SetOptions.merge()).awaitResult()
            outboxStore.markCompletedIfUnchanged(SyncOutboxOpType.FOLDER_UPSERT, folder.path, expectedEnqueuedAtMs)
            SinglePushOutcome.COMPLETED
        } catch (e: Exception) {
            Log.w(tag, "Folder push failed for ${folder.path}", e)
            outboxStore.recordFailure(SyncOutboxOpType.FOLDER_UPSERT, folder.path, e.message)
            if (scheduleOnFailure) backgroundScheduler.enqueueFlush()
            SinglePushOutcome.RETRYABLE_FAILURE
        }
    }

    private suspend fun pushFolderDeletedInternal(
        uid: String,
        db: FirebaseFirestore,
        path: String,
        expectedEnqueuedAtMs: Long,
        scheduleOnFailure: Boolean
    ): SinglePushOutcome {
        return try {
            val docId = SyncPayloadCodec.computeFolderDocId(path)
            val payload = mapOf(
                "path" to path,
                "deleted" to true,
                "updatedAt" to System.currentTimeMillis(),
                "deviceId" to deviceId
            )
            db.collection("users").document(uid).collection("folders").document(docId)
                .set(payload, SetOptions.merge()).awaitResult()
            outboxStore.markCompletedIfUnchanged(SyncOutboxOpType.FOLDER_DELETE, path, expectedEnqueuedAtMs)
            SinglePushOutcome.COMPLETED
        } catch (e: Exception) {
            Log.w(tag, "Folder delete push failed for $path", e)
            outboxStore.recordFailure(SyncOutboxOpType.FOLDER_DELETE, path, e.message)
            if (scheduleOnFailure) backgroundScheduler.enqueueFlush()
            SinglePushOutcome.RETRYABLE_FAILURE
        }
    }

    private suspend fun pushNoteDeletedInternal(
        uid: String,
        db: FirebaseFirestore,
        syncId: String,
        expectedEnqueuedAtMs: Long,
        scheduleOnFailure: Boolean
    ): SinglePushOutcome {
        return try {
            val payload = mapOf(
                "syncId" to syncId,
                "deleted" to true,
                "updatedAt" to System.currentTimeMillis(),
                "deviceId" to deviceId
            )
            db.collection("users").document(uid).collection("notes").document(syncId)
                .set(payload, SetOptions.merge()).awaitResult()
            outboxStore.markCompletedIfUnchanged(SyncOutboxOpType.NOTE_DELETE, syncId, expectedEnqueuedAtMs)
            SinglePushOutcome.COMPLETED
        } catch (e: Exception) {
            Log.w(tag, "Note delete push failed for $syncId", e)
            outboxStore.recordFailure(SyncOutboxOpType.NOTE_DELETE, syncId, e.message)
            if (scheduleOnFailure) backgroundScheduler.enqueueFlush()
            SinglePushOutcome.RETRYABLE_FAILURE
        }
    }

    private suspend fun pushNoteInternal(
        uid: String,
        db: FirebaseFirestore,
        noteWithPages: NoteWithPages,
        email: String?,
        expectedEnqueuedAtMs: Long,
        scheduleOnFailure: Boolean
    ): SinglePushOutcome {
        val note = noteWithPages.note
        return try {
            val uploadedRefs = mutableMapOf<String, Map<String, Any>>()
            var hadNeedsConsent = false
            var hadRetryableError = false
            var firstError: String? = null

            suspend fun uploadAsset(file: File, kind: String) {
                val targetEmail = email ?: return
                if (!file.exists()) return
                when (val outcome = driveAssets.uploadAssetIfMissingWithOutcome(targetEmail, file, kind)) {
                    is DriveAssetUploadOutcome.Success -> uploadedRefs[file.name] = outcome.ref.toMap()
                    is DriveAssetUploadOutcome.NeedsConsent -> hadNeedsConsent = true
                    is DriveAssetUploadOutcome.RetryableError -> {
                        hadRetryableError = true
                        if (firstError == null) firstError = outcome.message
                    }
                    DriveAssetUploadOutcome.MissingLocalFile -> Unit
                }
            }

            if (!email.isNullOrBlank()) {
                note.pdfPath?.let { pdfPath ->
                    uploadAsset(File(pdfPath), "pdf")
                }
                noteWithPages.pages.forEach { page ->
                    page.backgroundUri?.let { bgUri ->
                        if (!bgUri.contains("?pdfPage=") && (bgUri.startsWith("internal://") || bgUri.contains("inserted_images/"))) {
                            val fileName = extractMediaFileName(bgUri, "inserted_images")
                            if (fileName != null && !uploadedRefs.containsKey(fileName)) {
                                uploadAsset(File(context.filesDir, "inserted_images/$fileName"), "image")
                            }
                        }
                    }
                    page.imageData.forEach { img ->
                        val fileName = extractMediaFileName(img.uri, "inserted_images")
                        if (fileName != null && !uploadedRefs.containsKey(fileName)) {
                            uploadAsset(File(context.filesDir, "inserted_images/$fileName"), "image")
                        }
                    }
                    page.audioData.forEach { audio ->
                        val fileName = extractMediaFileName(audio.uri, "audio_notes")
                        if (fileName != null && !uploadedRefs.containsKey(fileName)) {
                            uploadAsset(File(context.filesDir, "audio_notes/$fileName"), "audio")
                        }
                    }
                }
            }

            val noteRef = db.collection("users")
                .document(uid)
                .collection("notes")
                .document(note.syncId)

            val remoteSnapshot = runCatching {
                withTimeoutOrNull(4000L) { noteRef.get().awaitResult() }
            }.getOrNull()
            val mergedAssets = mutableMapOf<String, Map<String, Any>>()
            @Suppress("UNCHECKED_CAST")
            val existingRemoteAssets = remoteSnapshot?.data?.get("assets") as? Map<String, Map<String, Any>>
            existingRemoteAssets?.forEach { (k, v) -> mergedAssets[k] = v }
            uploadedRefs.forEach { (k, v) -> mergedAssets[k] = v }

            val existingPagesSnapshot = noteRef.collection("pages").get().awaitResult()
            val batch = db.batch()
            val notePayload = mutableMapOf<String, Any>(
                "syncId" to note.syncId,
                "title" to note.title,
                "content" to note.content,
                "date" to note.date,
                "folder" to note.folder,
                "inTrash" to note.inTrash,
                "isInfinite" to note.isInfinite,
                "updatedAt" to note.updatedAt,
                "pdfPageCount" to note.pdfPageCount,
                "pageCount" to noteWithPages.pages.size,
                "deleted" to false,
                "deviceId" to deviceId
            )
            note.pdfPath?.let { notePayload["pdfFileName"] = File(it).name }
            if (mergedAssets.isNotEmpty() || remoteSnapshot != null) {
                notePayload["assets"] = mergedAssets
            }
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

            when {
                hadRetryableError -> {
                    outboxStore.recordFailure(SyncOutboxOpType.NOTE_UPSERT, note.syncId, firstError)
                    if (scheduleOnFailure) backgroundScheduler.enqueueFlush()
                    SinglePushOutcome.RETRYABLE_FAILURE
                }
                hadNeedsConsent -> SinglePushOutcome.NEEDS_CONSENT
                else -> {
                    outboxStore.markCompletedIfUnchanged(SyncOutboxOpType.NOTE_UPSERT, note.syncId, expectedEnqueuedAtMs)
                    SinglePushOutcome.COMPLETED
                }
            }
        } catch (e: Exception) {
            Log.w(tag, "Note push failed for ${note.syncId}", e)
            outboxStore.recordFailure(SyncOutboxOpType.NOTE_UPSERT, note.syncId, e.message)
            if (scheduleOnFailure) backgroundScheduler.enqueueFlush()
            SinglePushOutcome.RETRYABLE_FAILURE
        }
    }

    private suspend fun applyRemoteFonts(email: String, remoteFonts: List<RemoteFontDoc>) {
        remoteFonts.forEach { remote ->
            if (remote.deviceId == deviceId) return@forEach
            if (remote.deleted) {
                dao.deleteCustomFont(CustomFont(name = remote.name, fileName = remote.fileName))
            } else {
                if (remote.sha256.isNotBlank() && email.isNotBlank()) {
                    driveAssets.ensureAssetDownloaded(email, remote.sha256, remote.fileName, "font")
                }
                dao.insertCustomFont(CustomFont(name = remote.name, fileName = remote.fileName))
            }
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

    private suspend fun uploadMissingLocalData(remoteNoteIds: Set<String>, email: String?) {
        val localNotes = dao.getNotesWithPagesSync()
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
        data: Map<String, Any>,
        emailOverride: String? = null
    ) {
        val db = firestoreOrNull() ?: return
        val remoteUpdatedAt = (data["updatedAt"] as? Number)?.toLong() ?: 0L
        val remoteDeviceId = data["deviceId"] as? String
        val deleted = data["deleted"] as? Boolean ?: false
        val email = emailOverride ?: activeEmail
        val assetsMap = data["assets"] as? Map<String, Map<String, Any>> ?: emptyMap()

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
            if (!email.isNullOrBlank() && assetsMap.isNotEmpty()) {
                var downloadedAny = false
                assetsMap.values.forEach { refMap ->
                    val sha = refMap["sha256"] as? String ?: return@forEach
                    val fileName = refMap["fileName"] as? String ?: return@forEach
                    val kind = refMap["kind"] as? String ?: "image"
                    if (!driveAssets.hasLocalAsset(fileName, kind)) {
                        val file = driveAssets.ensureAssetDownloaded(email, sha, fileName, kind)
                        if (file != null) downloadedAny = true
                    }
                }
                if (downloadedAny) {
                    onRemoteNoteUpdated(syncId)
                }
            }
            return
        }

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

    private suspend fun runTrackedOutcome(block: suspend () -> SinglePushOutcome) {
        val count = pendingCounter.incrementAndGet()
        _state.update {
            it.copy(
                status = RealtimeSyncStatus.SYNCING,
                pendingOperations = count,
                queuedOperations = outboxStore.count(),
                errorMessage = null
            )
        }
        val outcome = try {
            block()
        } catch (e: Exception) {
            Log.w(tag, "Sync operation failed", e)
            SinglePushOutcome.RETRYABLE_FAILURE
        }
        val remaining = pendingCounter.updateAndGet { (it - 1).coerceAtLeast(0) }
        val queued = outboxStore.count()
        _state.update {
            it.copy(
                status = when {
                    remaining > 0 -> RealtimeSyncStatus.SYNCING
                    outcome == SinglePushOutcome.RETRYABLE_FAILURE -> RealtimeSyncStatus.ERROR
                    else -> RealtimeSyncStatus.SYNCED
                },
                pendingOperations = remaining,
                queuedOperations = queued,
                lastSyncedAtMs = if (outcome == SinglePushOutcome.COMPLETED) System.currentTimeMillis() else it.lastSyncedAtMs,
                errorMessage = if (outcome == SinglePushOutcome.RETRYABLE_FAILURE) "Queued for retry when online" else null
            )
        }
    }

    private fun markListenerSynced() {
        val remaining = pendingCounter.get().coerceAtLeast(0)
        _state.update {
            it.copy(
                status = if (remaining > 0) RealtimeSyncStatus.SYNCING else RealtimeSyncStatus.SYNCED,
                pendingOperations = remaining,
                queuedOperations = outboxStore.count(),
                lastSyncedAtMs = System.currentTimeMillis(),
                errorMessage = null
            )
        }
    }

    private enum class SinglePushOutcome {
        COMPLETED,
        NEEDS_CONSENT,
        RETRYABLE_FAILURE
    }

    private data class RemoteFolderDoc(
        val path: String,
        val name: String,
        val parentPath: String?,
        val deleted: Boolean,
        val deviceId: String?
    )

    private data class RemoteFontDoc(
        val name: String,
        val fileName: String,
        val sha256: String,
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
