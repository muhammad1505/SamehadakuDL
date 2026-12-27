package app.samehadaku.dl.data.download

import android.app.RecoverableSecurityException
import android.Manifest
import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.IntentSender
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.DocumentsContract
import android.provider.MediaStore
import android.util.Log
import androidx.annotation.RequiresApi
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.documentfile.provider.DocumentFile
import app.samehadaku.dl.core.EpisodeFiles
import app.samehadaku.dl.core.MimeTypes
import app.samehadaku.dl.core.SmartStoragePolicy
import app.samehadaku.dl.core.UrlUtils
import app.samehadaku.dl.data.playback.PlaybackPositionStore
import app.samehadaku.dl.data.settings.SettingsRepository
import app.samehadaku.dl.data.smartstorage.SmartStorageRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import java.io.FileNotFoundException
import java.io.FileOutputStream
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** The outcome of a single-location delete attempt. */
enum class DeleteOutcome {
    /** The entry was removed from this location. */
    DELETED,

    /** Nothing lived here, so there was nothing to remove. */
    ABSENT,

    /**
     * The provider refused the write. On Android 10+ this usually means the row
     * belongs to another installation and needs a user confirmation intent.
     */
    DENIED,
}

/**
 * What a whole-folder or whole-file deletion ended up doing, plus the system
 * confirmation request the UI has to launch when [confirmation] is set.
 */
data class DeletionResult(
    val deleted: Int = 0,
    val absent: Int = 0,
    val denied: Int = 0,
    val confirmation: IntentSender? = null,
)

/** A single video file discovered inside a collection folder. */
data class StoredFile(
    val name: String,
    val size: Long,
    val modifiedAt: Long,
    val uri: Uri?,
    val path: String? = null,
) {
    /** Smart Storage only tracks video files; archives and sidecars stay untouched. */
    val isVideo: Boolean get() = EpisodeFiles.isVideo(name)
}

/** A folder (one anime title) discovered in the download storage. */
data class StoredFolder(
    val name: String,
    val files: List<StoredFile>,
) {
    val totalBytes: Long get() = files.sumOf { it.size }
    val lastModified: Long get() = files.maxOfOrNull { it.modifiedAt } ?: 0L
}

/**
 * Result of a collection scan. [complete] is false when a configured storage
 * source could not be read, so callers that clear watch history based on a
 * missing file can wait for a reliable answer instead of trusting an empty list.
 */
data class CollectionScan(
    val folders: List<StoredFolder>,
    val complete: Boolean,
)

/**
 * Result of checking a file that has no provenance registry entry. Legacy
 * downloads are accepted only when the location, generated name pattern and
 * byte size all agree; everything else keeps the previous "not app-owned" rule.
 */
sealed interface LegacyDownloadCheck {
    data class Accepted(val location: String) : LegacyDownloadCheck
    data class Rejected(val reason: String) : LegacyDownloadCheck
}

@Singleton
class StorageWriter @Inject constructor(
    @ApplicationContext private val context: Context,
    private val settings: SettingsRepository,
    private val smartStorage: SmartStorageRepository,
    private val positions: PlaybackPositionStore,
) {

    suspend fun save(partFile: File, animeSlug: String, fileName: String): Boolean =
        withContext(Dispatchers.IO) {
            val safeSlug = UrlUtils.fileNameSafe(animeSlug).ifBlank { APP_FOLDER }
            val treeUri = runCatching { settings.currentDownloadTreeUri() }.getOrNull()
            val saved = try {
                if (!treeUri.isNullOrBlank()) {
                    saveToTree(partFile, Uri.parse(treeUri), safeSlug, fileName)
                } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    saveToMediaStore(partFile, safeSlug, fileName)
                } else {
                    saveToLegacyFolder(partFile, safeSlug, fileName)
                }
            } catch (_: Exception) {
                false
            }
            if (saved) {
                // Provenance for Smart Storage: only files written here may be
                // marked watched automatically or removed by the cleaner. A new
                // download replaces any earlier file with the same name, so old
                // watched markers, cleanup issues and resume positions must not
                // carry over and delete or skip the fresh file.
                runCatching {
                    smartStorage.removeWatched(safeSlug, fileName)
                    smartStorage.removePending(safeSlug, fileName)
                    smartStorage.removeIssue(safeSlug, fileName)
                    positions.clear(safeSlug, fileName)
                    smartStorage.rememberDownloadedFile(safeSlug, fileName, partFile.length())
                }
            }
            saved
        }

    /**
     * Checks every known location, not only the currently configured one. A file
     * downloaded before the user picked a custom SAF folder may still live in the
     * MediaStore app folder, and an old custom-folder file may survive after the
     * setting changes. Each location must match the recorded byte size exactly.
     */
    suspend fun existsWithSize(animeSlug: String, fileName: String, size: Long): Boolean =
        withContext(Dispatchers.IO) {
            if (size <= 0L) return@withContext false
            val safeSlug = UrlUtils.fileNameSafe(animeSlug).ifBlank { APP_FOLDER }
            val treeUri = runCatching { settings.currentDownloadTreeUri() }.getOrNull()
            try {
                val fromTree = if (!treeUri.isNullOrBlank()) {
                    existsInTree(Uri.parse(treeUri), safeSlug, fileName, size)
                } else {
                    false
                }
                val fromMediaStore = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    existsInMediaStore(safeSlug, fileName, size)
                } else {
                    false
                }
                val fromLegacy = legacyFiles(safeSlug, fileName).any { file ->
                    file.isFile && file.length() == size
                }
                fromTree || fromMediaStore || fromLegacy
            } catch (_: Exception) {
                false
            }
        }

    suspend fun findDownloadUri(animeSlug: String, fileName: String): Uri? =
        withContext(Dispatchers.IO) {
            val safeSlug = UrlUtils.fileNameSafe(animeSlug).ifBlank { APP_FOLDER }
            val treeUri = runCatching { settings.currentDownloadTreeUri() }.getOrNull()
            try {
                val fromTree = if (!treeUri.isNullOrBlank()) {
                    findInTree(Uri.parse(treeUri), safeSlug, fileName)
                } else {
                    null
                }
                val fromMediaStore = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    findInMediaStore(safeSlug, fileName)
                } else {
                    null
                }
                fromTree ?: fromMediaStore ?: legacyUri(safeSlug, fileName)
            } catch (_: Exception) {
                null
            }
        }

    /**
     * Recognizes a download that predates the provenance registry (or survived an
     * app-data reset). The check is deliberately narrow:
     *
     * - MediaStore rows owned by this package are trusted directly.
     * - Files in `Download/SaKura` (or the pre-rename `Download/SamehadakuDL`) or the
     *   app-private download folder are
     *   trusted when their name matches the generated download pattern.
     * - A custom SAF folder is trusted only with the same generated name pattern.
     * - The byte length must always match the listing Koleksi showed.
     *
     * Returning the reason lets Smart Storage write the decision to the in-app log.
     */
    suspend fun recognizeLegacyDownload(
        folderName: String,
        fileName: String,
        size: Long,
    ): LegacyDownloadCheck = withContext(Dispatchers.IO) {
        if (!isSafeName(folderName) || !isSafeName(fileName)) {
            return@withContext LegacyDownloadCheck.Rejected(
                "nama folder atau file tidak aman",
            )
        }
        if (!EpisodeFiles.isVideo(fileName)) {
            return@withContext LegacyDownloadCheck.Rejected("bukan file video")
        }
        if (!SmartStoragePolicy.hasUsableSize(size)) {
            return@withContext LegacyDownloadCheck.Rejected("ukuran file tidak diketahui")
        }

        val safeSlug = UrlUtils.fileNameSafe(folderName).ifBlank { APP_FOLDER }
        val namedLikeDownload = SmartStoragePolicy.looksLikeAppDownloadName(fileName)
        val rejectionReasons = mutableListOf<String>()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            when (
                val media = runCatching {
                    mediaStoreProvenance(safeSlug, fileName, size, namedLikeDownload)
                }.onFailure {
                    Log.w(TAG, "provenance media check failed", it)
                }.getOrNull()
            ) {
                is LegacyDownloadCheck.Accepted -> return@withContext media
                is LegacyDownloadCheck.Rejected -> rejectionReasons += media.reason
                null -> Unit
            }
        }

        val treeUri = runCatching { settings.currentDownloadTreeUri() }.getOrNull()
        if (!treeUri.isNullOrBlank()) {
            val treeLength = runCatching {
                treeFileLength(Uri.parse(treeUri), safeSlug, fileName)
            }.onFailure {
                Log.w(TAG, "provenance tree check failed", it)
            }.getOrNull()
            when {
                treeLength == null -> Unit
                treeLength != size -> rejectionReasons +=
                    "ukuran file di folder pilihan berbeda dari yang tercatat"

                namedLikeDownload -> return@withContext LegacyDownloadCheck.Accepted(
                    "folder pilihan dengan pola nama unduhan aplikasi",
                )

                else -> rejectionReasons +=
                    "file di folder pilihan tidak memakai pola nama unduhan aplikasi"
            }
        }

        // Both the current and the pre-SaKura app folder count as the app's own
        // storage, so episodes downloaded before the rename stay recognized.
        val legacyLength = runCatching {
            legacyFiles(safeSlug, fileName).firstOrNull { it.isFile }?.length()
        }.getOrNull()
        when {
            legacyLength == null -> Unit
            legacyLength != size -> rejectionReasons +=
                "ukuran file di folder privat aplikasi berubah"

            namedLikeDownload -> return@withContext LegacyDownloadCheck.Accepted(
                "folder privat aplikasi dengan pola nama unduhan aplikasi",
            )

            else -> rejectionReasons +=
                "file di folder privat aplikasi tidak memakai pola nama unduhan aplikasi"
        }

        LegacyDownloadCheck.Rejected(
            rejectionReasons.distinct().joinToString("; ").ifBlank {
                "tidak ada catatan unduhan dan file tidak ditemukan di lokasi " +
                    "unduhan aplikasi"
            },
        )
    }

    /**
     * Deletes one episode from wherever it is stored. It shares the collection path so
     * a file written by an earlier installation can be removed after the system
     * confirmation instead of failing with "izin penyimpanan dicabut".
     */
    suspend fun deleteDownload(animeSlug: String, fileName: String): DeletionResult {
        val safeSlug = UrlUtils.fileNameSafe(animeSlug).ifBlank { APP_FOLDER }
        return deleteStoredFile(safeSlug, fileName)
    }

    /**
     * Scans every known download location and merges the results, so the collection
     * never comes back empty just because one storage backend is unavailable
     * (expired SAF permission, MediaStore quirks, missing legacy folder, ...).
     */
    suspend fun scanCollections(): List<StoredFolder> = scanCollectionsChecked().folders

    /**
     * Same scan as [scanCollections], plus whether every configured storage
     * source answered. Use this before deleting history for "missing" files:
     * an unavailable provider must not look like an empty download folder.
     */
    suspend fun scanCollectionsChecked(): CollectionScan =
        withContext(Dispatchers.IO) {
            val merged = LinkedHashMap<String, LinkedHashMap<String, StoredFile>>()
            var complete = true

            fun absorb(folders: List<StoredFolder>?) {
                if (folders == null) {
                    complete = false
                    return
                }
                for (folder in folders) {
                    val target = merged.getOrPut(folder.name) { LinkedHashMap() }
                    for (file in folder.files) {
                        target.putIfAbsent("${file.name.lowercase()}|${file.size}", file)
                    }
                }
            }

            val treeSetting = runCatching { settings.currentDownloadTreeUri() }
            if (treeSetting.isFailure) complete = false
            val treeUri = treeSetting.getOrNull()
            if (!treeUri.isNullOrBlank()) {
                val uri = runCatching { Uri.parse(treeUri) }.getOrNull()
                if (uri == null ||
                    !runCatching { hasFolderAccess() }.getOrDefault(false)
                ) {
                    complete = false
                } else {
                    absorb(
                        runCatching { scanTreeCollections(uri) }
                            .onFailure { Log.w(TAG, "tree scan failed", it) }
                            .getOrNull(),
                    )
                }
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                absorb(
                    runCatching { scanMediaStoreCollections() }
                        .onFailure { Log.w(TAG, "mediastore scan failed", it) }
                        .getOrNull(),
                )
            }
            absorb(
                runCatching { scanLegacyCollections() }
                    .onFailure { Log.w(TAG, "legacy scan failed", it) }
                    .getOrNull(),
            )

            val result = merged.map { (name, files) ->
                StoredFolder(
                    name = name,
                    files = files.values.sortedByDescending { it.modifiedAt },
                )
            }.filter { it.files.isNotEmpty() }
                .sortedBy { it.name.lowercase() }
            Log.d(TAG, "scanCollections -> ${result.size} folders, tree=$treeUri, complete=$complete")
            CollectionScan(result, complete)
        }

    /** Human readable description of the active download location. */
    suspend fun describeActiveLocation(): String =
        withContext(Dispatchers.IO) {
            val treeUri = runCatching { settings.currentDownloadTreeUri() }.getOrNull()
            when {
                !treeUri.isNullOrBlank() -> "Folder kustom: ${prettyTreePath(Uri.parse(treeUri))}"
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q -> "Download/$APP_FOLDER"
                else -> "Android/data/${context.packageName}/files/Download/$APP_FOLDER"
            }
        }

    /**
     * Whether the saved download folder still works: the URI must carry a persisted
     * read+write grant and the tree must still be writable.
     *
     * The saved URI is only a string; uninstalling, clearing app data, deleting the
     * folder by hand, or a provider revoking the grant leaves it behind without any
     * access. Callers use this to decide whether a delete really needs a fresh folder
     * pick, instead of trusting the URI and dead-ending on "izin tulis ditolak".
     */
    suspend fun hasFolderAccess(): Boolean =
        withContext(Dispatchers.IO) {
            val stored = runCatching { settings.currentDownloadTreeUri() }.getOrNull()
            if (stored.isNullOrBlank()) return@withContext false
            val uri = runCatching { Uri.parse(stored) }.getOrNull()
                ?: return@withContext false
            val granted = runCatching { context.contentResolver.persistedUriPermissions }
                .getOrDefault(emptyList())
                .any { permission ->
                    permission.uri == uri &&
                        permission.isReadPermission &&
                        permission.isWritePermission
                }
            val writable = granted && runCatching {
                DocumentFile.fromTreeUri(context, uri)?.canWrite() == true
            }.getOrDefault(false)
            Log.d(TAG, "folder access granted=$granted writable=$writable tree=$uri")
            writable
        }

    /**
     * Document URI the SAF folder picker should open in.
     *
     * Opening the picker at the storage root is what nudges users into granting
     * `Download` itself, which Android 11+ refuses ("folder terlalu sensitif") and which
     * leaves the app unable to reach the episode folders. Starting at the saved tree, or
     * else at `Download/SaKura`, keeps the grant one tap away and inside the app
     * folder. The picker falls back to its default location when the URI does not exist.
     */
    suspend fun pickerInitialUri(): Uri? =
        withContext(Dispatchers.IO) {
            val saved = runCatching { settings.currentDownloadTreeUri() }.getOrNull()
                ?.let { stored -> runCatching { Uri.parse(stored) }.getOrNull() }
            val savedDocument = if (saved != null && hasFolderAccess()) {
                runCatching {
                    DocumentsContract.buildDocumentUriUsingTree(
                        saved,
                        DocumentsContract.getTreeDocumentId(saved),
                    )
                }.getOrNull()
            } else {
                null
            }
            savedDocument ?: runCatching {
                DocumentsContract.buildDocumentUri(
                    "com.android.externalstorage.documents",
                    "primary:Download/$APP_FOLDER",
                )
            }.getOrNull()
        }

    /**
     * Whether [treeUri] really contains the folder being deleted, either directly or one
     * level down inside `SaKura` / `SamehadakuDL`.
     *
     * The picker returns whatever the user tapped, so a wrong choice (their whole
     * Documents tree, another anime folder) used to be saved as the download location and
     * the delete then stalled with "penyimpanan menolak izin tulis". Checking the folder
     * first lets the app ask again instead of storing a location that cannot work.
     */
    suspend fun treeHoldsFolder(treeUri: Uri, folderName: String): Boolean =
        withContext(Dispatchers.IO) {
            if (!isSafeName(folderName)) return@withContext false
            val tree = runCatching { DocumentFile.fromTreeUri(context, treeUri) }
                .getOrNull() ?: return@withContext false
            val holds = treeCollectionDirectories(tree, folderName).isNotEmpty()
            Log.d(TAG, "tree holds folder=$holds name=$folderName tree=$treeUri")
            holds
        }

    /**
     * Deletes a collection folder and every file inside it, across all locations.
     *
     * MediaStore refuses silent deletes for rows this installation did not create, so
     * the result can carry a [DeletionResult.confirmation] the caller must launch
     * before retrying; that is what previously looked like "permission revoked".
     */
    suspend fun deleteFolder(folderName: String): DeletionResult =
        withContext(Dispatchers.IO) {
            if (!isSafeName(folderName)) return@withContext DeletionResult(denied = 1)
            var deleted = 0
            var absent = 0
            var denied = 0
            var confirmation: IntentSender? = null

            val treeUri = runCatching { settings.currentDownloadTreeUri() }.getOrNull()
            if (!treeUri.isNullOrBlank()) {
                val tree = runCatching { deleteFolderInTree(Uri.parse(treeUri), folderName) }
                    .getOrElse {
                        Log.w(TAG, "tree folder delete failed", it)
                        DeletionResult(denied = 1)
                    }
                deleted += tree.deleted
                absent += tree.absent
                denied += tree.denied
                confirmation = confirmation ?: tree.confirmation
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val media = runCatching { deleteFolderInMediaStore(folderName) }
                    .getOrElse {
                        Log.w(TAG, "media folder delete failed", it)
                        DeletionResult(denied = 1)
                    }
                deleted += media.deleted
                absent += media.absent
                denied += media.denied
                confirmation = confirmation ?: media.confirmation
            }
            when (deleteFolderInLegacy(folderName)) {
                DeleteOutcome.DELETED -> deleted++
                DeleteOutcome.ABSENT -> Unit
                DeleteOutcome.DENIED -> denied++
            }

            val result = DeletionResult(deleted, absent, denied, confirmation)
            if (result.confirmation == null && result.denied == 0 &&
                (result.deleted > 0 || result.absent > 0)
            ) {
                // The folder is gone, so its resume entries must not keep pointing
                // at deleted episodes in "Lanjut Nonton".
                runCatching { positions.clearFolder(folderName) }
            }
            result
        }

    /** Deletes one stored file from every location that holds it. */
    suspend fun deleteStoredFile(folderName: String, fileName: String): DeletionResult =
        withContext(Dispatchers.IO) {
            if (!isSafeName(folderName) || !isSafeName(fileName)) {
                return@withContext DeletionResult(denied = 1)
            }
            var deleted = 0
            var absent = 0
            var denied = 0
            var confirmation: IntentSender? = null

            fun record(outcome: DeleteOutcome) {
                when (outcome) {
                    DeleteOutcome.DELETED -> deleted++
                    DeleteOutcome.ABSENT -> absent++
                    DeleteOutcome.DENIED -> denied++
                }
            }

            val treeUri = runCatching { settings.currentDownloadTreeUri() }.getOrNull()
            if (!treeUri.isNullOrBlank()) {
                record(
                    runCatching { deleteFileInTree(Uri.parse(treeUri), folderName, fileName) }
                        .getOrElse {
                            Log.w(TAG, "tree file delete failed", it)
                            DeleteOutcome.DENIED
                        },
                )
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val media = runCatching { deleteFileInMediaStore(folderName, fileName) }
                    .getOrElse { error ->
                        val sender = recoverableIntent(error)
                        if (sender != null) {
                            confirmation = sender
                            Pair(DeleteOutcome.ABSENT, null as IntentSender?)
                        } else {
                            Log.w(TAG, "media file delete failed", error)
                            Pair(DeleteOutcome.DENIED, null as IntentSender?)
                        }
                    }
                deleted += if (media.first == DeleteOutcome.DELETED) 1 else 0
                absent += if (media.first == DeleteOutcome.ABSENT) 1 else 0
                denied += if (media.first == DeleteOutcome.DENIED) 1 else 0
                confirmation = confirmation ?: media.second
            }
            when (val outcome = runCatching { deleteFileInLegacy(folderName, fileName) }
                    .getOrElse {
                        Log.w(TAG, "legacy file delete failed", it)
                        DeleteOutcome.DENIED
                    }) {
                DeleteOutcome.DELETED -> deleted++
                DeleteOutcome.ABSENT -> absent++
                DeleteOutcome.DENIED -> denied++
            }

            // A SAF folder inside Download is also indexed by MediaStore. Once one
            // location really removed the file, a leftover row elsewhere is not a
            // refused delete; reporting it as "izin ditolak" kept the watched
            // marker forever even though the episode was already gone.
            if (deleted > 0) {
                if (denied > 0 || confirmation != null) {
                    Log.d(
                        TAG,
                        "file already deleted; ignoring leftover denied=$denied " +
                            "confirmation=${confirmation != null}",
                    )
                }
                removeEmptyFolderHere(folderName)
                runCatching { positions.clear(folderName, fileName) }
                return@withContext DeletionResult(deleted = deleted, absent = absent)
            }

            val result = DeletionResult(deleted, absent, denied, confirmation)
            if (result.confirmation == null && result.denied == 0 && result.absent > 0) {
                // The episode is already gone from every location. Drop its resume
                // entry so "Lanjut Nonton" does not open a missing file.
                runCatching { positions.clear(folderName, fileName) }
            }
            result
        }

    /**
     * Deletes the episode folder once it holds no file anymore.
     *
     * Smart Storage removes files one by one, so without this the anime folder
     * stayed behind empty. Only a folder without any child is removed; anything
     * else inside it keeps the folder untouched.
     */
    suspend fun removeEmptyFolder(folderName: String): Boolean =
        withContext(Dispatchers.IO) {
            val safe = UrlUtils.fileNameSafe(folderName)
            if (safe.isBlank()) return@withContext false
            removeEmptyFolderHere(safe)
        }

    private suspend fun removeEmptyFolderHere(folderName: String): Boolean {
        var removed = false
        val treeUri = runCatching { settings.currentDownloadTreeUri() }.getOrNull()
        if (!treeUri.isNullOrBlank()) {
            removed = runCatching {
                removeEmptyFolderInTree(Uri.parse(treeUri), folderName)
            }.onFailure {
                Log.w(TAG, "tree empty folder delete failed", it)
            }.getOrDefault(false) || removed
        }
        removed = runCatching { removeEmptyFolderInLegacy(folderName) }
            .onFailure { Log.w(TAG, "legacy empty folder delete failed", it) }
            .getOrDefault(false) || removed
        if (removed) Log.d(TAG, "empty folder removed: $folderName")
        return removed
    }

    private fun removeEmptyFolderInTree(treeUri: Uri, folderName: String): Boolean {
        val tree = DocumentFile.fromTreeUri(context, treeUri) ?: return false
        var removed = false
        for (directory in treeCollectionDirectories(tree, folderName)) {
            val empty = runCatching { directory.listFiles().isEmpty() }.getOrDefault(false)
            if (empty && directory.delete()) removed = true
        }
        return removed
    }

    private fun removeEmptyFolderInLegacy(folderName: String): Boolean {
        var removed = false
        for (appFolder in APP_FOLDERS) {
            val directory = File(legacyBase(), "$appFolder/$folderName")
            if (!directory.isDirectory) continue
            val empty = directory.listFiles()?.isEmpty() ?: false
            if (empty && directory.delete()) removed = true
        }
        return removed
    }

    /**
     * Scans the picked folder and, when the user selected a parent such as Download,
     * the app folder inside it. Only folders that actually hold episode files become
     * collections, so unrelated folders in a shared download location stay hidden.
     */
    private fun scanTreeCollections(treeUri: Uri): List<StoredFolder>? {
        val tree = DocumentFile.fromTreeUri(context, treeUri) ?: return null
        val folders = mutableListOf<StoredFolder>()
        folders += treeCollectionFolders(tree)
        for (appFolder in APP_FOLDERS) {
            val directory = tree.findFile(appFolder)?.takeIf { it.isDirectory } ?: continue
            folders += treeCollectionFolders(directory)
        }
        return folders
    }

    private fun treeCollectionFolders(root: DocumentFile): List<StoredFolder> =
        root.listFiles()
            .filter { it.isDirectory }
            .filter { directory ->
                val name = directory.name.orEmpty()
                name.isNotBlank() &&
                    !name.startsWith(".") &&
                    !isAppFolderName(name)
            }
            .mapNotNull { directory ->
                val folderName = directory.name ?: return@mapNotNull null
                val files = directory.listFiles()
                    .filter { it.isFile && EpisodeFiles.isEpisode(it.name.orEmpty()) }
                    .mapNotNull { file ->
                        val name = file.name ?: return@mapNotNull null
                        StoredFile(
                            name = name,
                            size = file.length(),
                            modifiedAt = file.lastModified(),
                            uri = file.uri,
                        )
                    }
                if (files.isEmpty()) null else StoredFolder(folderName, files)
            }

    /**
     * Read access to shared storage goes through the `files` collection, never through
     * `downloads`: providers index a finished episode by its MIME type, so an `.mkv`
     * becomes a video row and disappears from the `downloads` collection even though
     * it sits in `Download/SaKura/`. That mismatch is what left Koleksi empty
     * while the folder was clearly on disk. Writes keep using [MediaStore.Downloads].
     */
    @RequiresApi(Build.VERSION_CODES.Q)
    private fun mediaFileCollection(): Uri =
        MediaStore.Files.getContentUri(MediaStore.VOLUME_EXTERNAL)

    /**
     * Lists finished MediaStore files inside the app download folder.
     *
     * The relative path is the stable link between the app and its files. Matching
     * only `OWNER_PACKAGE_NAME` made Koleksi empty on providers that leave that
     * column empty or redact it. With READ_MEDIA_VIDEO/READ_EXTERNAL_STORAGE this
     * query also returns episodes written by an earlier installation, so old
     * downloads reappear without SAF. The path filter keeps Koleksi scoped to our
     * own folder instead of turning it into a gallery browser.
     */
    @RequiresApi(Build.VERSION_CODES.Q)
    private fun scanMediaStoreCollections(): List<StoredFolder>? {
        val projection = arrayOf(
            MediaStore.MediaColumns._ID,
            MediaStore.MediaColumns.DISPLAY_NAME,
            MediaStore.MediaColumns.SIZE,
            MediaStore.MediaColumns.DATE_MODIFIED,
            MediaStore.MediaColumns.RELATIVE_PATH,
            MediaStore.MediaColumns.IS_PENDING,
        )
        val folders = LinkedHashMap<String, MutableList<StoredFile>>()
        val selection = "${MediaStore.MediaColumns.IS_PENDING}=0 AND " +
            appFolderLikeClause(MediaStore.MediaColumns.RELATIVE_PATH)
        val cursor = context.contentResolver.query(
            mediaFileCollection(),
            projection,
            selection,
            appFolderLikeArgs(),
            null,
        )
        if (cursor == null) {
            Log.w(TAG, "media query returned null cursor")
            return null
        }
        cursor.use {
            Log.d(TAG, "media cursor rows=${it.count}")
            val idIndex = it.getColumnIndexOrThrow(MediaStore.MediaColumns._ID)
            val nameIndex = it.getColumnIndexOrThrow(MediaStore.MediaColumns.DISPLAY_NAME)
            val sizeIndex = it.getColumnIndexOrThrow(MediaStore.MediaColumns.SIZE)
            val dateIndex = it.getColumnIndexOrThrow(MediaStore.MediaColumns.DATE_MODIFIED)
            val pathIndex = it.getColumnIndexOrThrow(MediaStore.MediaColumns.RELATIVE_PATH)
            val pendingIndex = it.getColumnIndex(MediaStore.MediaColumns.IS_PENDING)
            while (it.moveToNext()) {
                if (pendingIndex >= 0 && it.getInt(pendingIndex) == 1) continue
                val name = it.getString(nameIndex)
                if (name.isNullOrBlank() || !EpisodeFiles.isEpisode(name)) continue
                val relativePath = it.getString(pathIndex)?.trim('/').orEmpty()
                // The folder containing the file is the anime folder in every layout
                // we write, including when the file sits directly in our root folder.
                val folderName = relativePath.substringAfterLast('/')
                if (folderName.isBlank()) continue
                if (isAppFolderName(folderName)) continue
                val size = if (sizeIndex >= 0) it.getLong(sizeIndex) else 0L
                val mediaUri = ContentUris.withAppendedId(
                    mediaFileCollection(),
                    it.getLong(idIndex),
                )
                // Rows outlive files when the delete ran through SAF or the legacy
                // File API, because the media index updates later. Listing such a row
                // put an already deleted episode back into Koleksi.
                if (!mediaRowStillHasFile(mediaUri, size)) {
                    Log.d(TAG, "media row dropped, file is gone: $name")
                    continue
                }
                folders.getOrPut(folderName) { mutableListOf() }.add(
                    StoredFile(
                        name = name,
                        size = size,
                        modifiedAt = if (dateIndex >= 0) {
                            it.getLong(dateIndex) * 1000L
                        } else {
                            0L
                        },
                        uri = mediaUri,
                    ),
                )
            }
        }
        Log.d(TAG, "media scan folders=${folders.size} files=${folders.values.sumOf { it.size }}")
        return folders.map { (name, files) -> StoredFolder(name, files) }
    }

    /**
     * Proves a media row still points at a readable file with the listed size. Only a
     * missing file counts as gone; a provider or permission quirk keeps the row so a
     * real episode never disappears from Koleksi.
     */
    @RequiresApi(Build.VERSION_CODES.Q)
    private fun mediaRowStillHasFile(uri: Uri, size: Long): Boolean =
        try {
            val descriptor = context.contentResolver.openAssetFileDescriptor(uri, "r")
            if (descriptor == null) {
                false
            } else {
                descriptor.use { file ->
                    val length = file.length
                    length <= 0L || size <= 0L || length == size
                }
            }
        } catch (_: FileNotFoundException) {
            false
        } catch (_: Exception) {
            true
        }

    private fun scanLegacyCollections(): List<StoredFolder>? {
        val folders = mutableListOf<StoredFolder>()
        for (appFolder in APP_FOLDERS) {
            val root = File(legacyBase(), appFolder)
            if (!root.isDirectory) continue
            val entries = root.listFiles() ?: return null
            for (directory in entries) {
                if (!directory.isDirectory) continue
                val files = directory.listFiles() ?: return null
                val videos = files
                    .filter { it.isFile && EpisodeFiles.isEpisode(it.name) }
                    .map { file ->
                        StoredFile(
                            name = file.name,
                            size = file.length(),
                            modifiedAt = file.lastModified(),
                            uri = null,
                            path = file.absolutePath,
                        )
                    }
                if (videos.isNotEmpty()) {
                    folders += StoredFolder(directory.name, videos)
                }
            }
        }
        return folders
    }

    /**
     * Deletes every entry inside one SAF folder, then the folder itself. Anything the
     * provider refuses is reported as denied so the caller never claims success while
     * files are still sitting on disk.
     */
    private fun deleteFolderInTree(treeUri: Uri, folderName: String): DeletionResult {
        val tree = DocumentFile.fromTreeUri(context, treeUri) ?: return DeletionResult()
        val directories = treeCollectionDirectories(tree, folderName)
        if (directories.isEmpty()) return DeletionResult()
        var deleted = 0
        var denied = 0
        for (directory in directories) {
            directory.listFiles().forEach { entry ->
                if (entry.delete()) deleted++ else denied++
            }
        }
        if (denied == 0) {
            directories.forEach { directory -> runCatching { directory.delete() } }
        }
        return DeletionResult(deleted = deleted, denied = denied)
    }

    /**
     * Deletes every file stored in one MediaStore collection folder. Files live in
     * `.../SaKura/<folder>/` (or the old `SamehadakuDL` folder), so the folder name
     * must be compared with the
     * file's parent segment instead of its full relative path. The path filter also
     * works when an OEM leaves `OWNER_PACKAGE_NAME` empty.
     */
    @RequiresApi(Build.VERSION_CODES.Q)
    private fun deleteFolderInMediaStore(folderName: String): DeletionResult {
        val ids = mediaIdsInFolder(folderName)
        if (ids.isEmpty()) return DeletionResult(absent = 1)
        val result = deleteMediaRows(ids)
        // The anime directory itself is not indexed by MediaStore; drop it when the
        // provider no longer reports any file inside it.
        if (result.denied == 0 && result.confirmation == null) pruneEmptyMediaFolder(folderName)
        return result
    }

    /**
     * Deletes MediaStore rows in one batch through the `Downloads` collection.
     *
     * A batch delete can return zero rows without throwing anything: providers ignore
     * rows this installation does not own instead of raising
     * [RecoverableSecurityException]. Treating that zero as "already gone" is what made
     * the UI claim "sudah tidak ada" while the file was still on disk, so anything the
     * batch leaves behind is retried row by row and reported as denied when it survives.
     */
    @RequiresApi(Build.VERSION_CODES.Q)
    private fun deleteMediaRows(ids: List<Long>): DeletionResult {
        if (ids.isEmpty()) return DeletionResult(absent = 1)
        val selection = "${MediaStore.MediaColumns._ID} IN (${ids.joinToString(",")})"
        val removed = try {
            context.contentResolver.delete(
                MediaStore.Downloads.EXTERNAL_CONTENT_URI,
                selection,
                null,
            )
        } catch (error: Exception) {
            val sender = recoverableIntent(error)
            if (sender != null) {
                Log.i(TAG, "media delete needs user confirmation for ${ids.size} rows")
                return DeletionResult(denied = ids.size, confirmation = sender)
            }
            Log.w(TAG, "media bulk delete failed", error)
            0
        }
        Log.d(TAG, "media bulk delete requested=${ids.size} removed=$removed")

        val remaining = ids.filter { mediaRowExists(it) }
        val gone = ids.size - remaining.size
        if (remaining.isEmpty()) return DeletionResult(deleted = gone)

        // Android 11+ has one sanctioned way to delete rows this app does not own: a single
        // system dialog for the whole batch. The row-by-row retry below cannot produce it,
        // so without this the delete ends as "penyimpanan menolak izin tulis".
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val sender = deleteRequestSender(remaining)
            if (sender != null) {
                Log.i(TAG, "media delete asks system dialog for ${remaining.size} rows")
                return DeletionResult(
                    deleted = gone,
                    denied = remaining.size,
                    confirmation = sender,
                )
            }
        }

        // Retry what the batch did not touch: some providers raise the confirmation
        // exception only for single-item deletes.
        val single = fallbackDeleteOneByOne(remaining)
        Log.d(
            TAG,
            "media delete retry requested=${remaining.size} deleted=${single.deleted} " +
                "absent=${single.absent} denied=${single.denied}",
        )
        return DeletionResult(
            deleted = gone + single.deleted,
            absent = single.absent,
            denied = single.denied,
            confirmation = single.confirmation,
        )
    }

    /** System "izinkan hapus" dialog covering a batch of MediaStore rows (Android 11+). */
    @RequiresApi(Build.VERSION_CODES.R)
    private fun deleteRequestSender(ids: List<Long>): IntentSender? {
        if (ids.isEmpty()) return null
        val uris = ids.map { id ->
            ContentUris.withAppendedId(MediaStore.Downloads.EXTERNAL_CONTENT_URI, id)
        }
        return runCatching {
            MediaStore.createDeleteRequest(context.contentResolver, uris).intentSender
        }.onFailure { error ->
            Log.w(TAG, "createDeleteRequest failed", error)
        }.getOrNull()
    }

    /** Retries each row separately, collecting the first confirmation request found. */
    @RequiresApi(Build.VERSION_CODES.Q)
    private fun fallbackDeleteOneByOne(ids: List<Long>): DeletionResult {
        var deleted = 0
        var absent = 0
        var denied = 0
        var confirmation: IntentSender? = null
        for (id in ids) {
            val uri = ContentUris.withAppendedId(MediaStore.Downloads.EXTERNAL_CONTENT_URI, id)
            val removed = try {
                context.contentResolver.delete(uri, null, null)
            } catch (error: Exception) {
                val sender = recoverableIntent(error)
                if (sender != null && confirmation == null) confirmation = sender
                denied++
                continue
            }
            when {
                removed > 0 -> deleted++
                // Zero deletes with the row still there means the provider refused,
                // not that the file was already gone.
                mediaRowExists(id) -> denied++
                else -> absent++
            }
        }
        return DeletionResult(deleted, absent, denied, confirmation)
    }

    /** True when MediaStore still lists the row, used to tell denial apart from absence. */
    @RequiresApi(Build.VERSION_CODES.Q)
    private fun mediaRowExists(id: Long): Boolean =
        context.contentResolver.query(
            ContentUris.withAppendedId(mediaFileCollection(), id),
            arrayOf(MediaStore.MediaColumns._ID),
            null,
            null,
            null,
        )?.use { cursor -> cursor.moveToFirst() } ?: false

    @RequiresApi(Build.VERSION_CODES.Q)
    private fun mediaIdsInFolder(folderName: String): List<Long> {
        val projection = arrayOf(
            MediaStore.MediaColumns._ID,
            MediaStore.MediaColumns.RELATIVE_PATH,
        )
        val ids = mutableListOf<Long>()
        context.contentResolver.query(
            mediaFileCollection(),
            projection,
            appFolderLikeClause(MediaStore.MediaColumns.RELATIVE_PATH),
            APP_FOLDERS.map { appFolder -> "%/$appFolder%" }.toTypedArray(),
            null,
        )?.use { cursor ->
            val idIndex = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns._ID)
            val pathIndex = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns.RELATIVE_PATH)
            while (cursor.moveToNext()) {
                val path = cursor.getString(pathIndex)?.trim('/') ?: continue
                val parent = path.substringAfterLast('/')
                if (parent.equals(folderName, ignoreCase = true)) ids.add(cursor.getLong(idIndex))
            }
        }
        return ids
    }

    /** Removes the leftover directory on disk once MediaStore has no rows for it. */
    private fun pruneEmptyMediaFolder(folderName: String) {
        for (appFolder in APP_FOLDERS) {
            val directory = File(
                Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS),
                "$appFolder/$folderName",
            )
            if (directory.isDirectory && directory.listFiles().isNullOrEmpty()) {
                runCatching { directory.delete() }
            }
        }
    }

    /** Unwraps the system confirmation intent carried by a recoverable security error. */
    private fun recoverableIntent(error: Throwable): IntentSender? {
        var current: Throwable? = error
        while (current != null) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q &&
                current is RecoverableSecurityException
            ) {
                @Suppress("DEPRECATION")
                return current.userAction?.actionIntent?.intentSender
            }
            current = current.cause
        }
        return null
    }

    private fun deleteFolderInLegacy(folderName: String): DeleteOutcome {
        val outcomes = APP_FOLDERS.map { appFolder ->
            deleteFolderInLegacyRoot(appFolder, folderName)
        }
        return when {
            outcomes.any { it == DeleteOutcome.DENIED } -> DeleteOutcome.DENIED
            outcomes.any { it == DeleteOutcome.DELETED } -> DeleteOutcome.DELETED
            else -> DeleteOutcome.ABSENT
        }
    }

    private fun deleteFolderInLegacyRoot(appFolder: String, folderName: String): DeleteOutcome {
        val directory = File(legacyBase(), "$appFolder/$folderName")
        if (!directory.isDirectory) return DeleteOutcome.ABSENT
        var removed = 0
        var blocked = false
        directory.listFiles()?.filter { it.isFile }?.forEach { file ->
            if (file.delete()) removed++ else blocked = true
        }
        if (!blocked && directory.listFiles()?.isEmpty() == true) {
            if (!directory.delete()) blocked = true
        }
        return when {
            blocked -> DeleteOutcome.DENIED
            removed > 0 || directoryAbsentOrGone(directory) -> DeleteOutcome.DELETED
            else -> DeleteOutcome.ABSENT
        }
    }

    private fun directoryAbsentOrGone(directory: File): Boolean = !directory.exists()

    /** Returns [DeleteOutcome.ABSENT] when the file simply is not in that location. */
    private fun deleteFileInTree(treeUri: Uri, folderName: String, fileName: String): DeleteOutcome {
        val tree = DocumentFile.fromTreeUri(context, treeUri) ?: return DeleteOutcome.ABSENT
        var deleted = false

        fun attempt(): Boolean {
            var blocked = false
            for (directory in treeCollectionDirectories(tree, folderName)) {
                val file = directory.findFile(fileName) ?: continue
                if (file.delete()) deleted = true else blocked = true
            }
            return blocked
        }

        var denied = attempt()
        if (denied) {
            // The folder picker sometimes leaves only a read grant behind (older
            // installs, cleared app data). Re-taking read+write costs nothing
            // when the system already holds it and fixes the "izin ditolak" that
            // otherwise kept every watched episode from being cleaned up.
            val retaken = runCatching {
                context.contentResolver.takePersistableUriPermission(
                    treeUri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION or
                        Intent.FLAG_GRANT_WRITE_URI_PERMISSION,
                )
            }.isSuccess
            if (retaken) {
                Log.i(TAG, "retrying tree delete after re-taking folder permission")
                denied = attempt()
            }
        }
        return when {
            denied -> DeleteOutcome.DENIED
            deleted -> DeleteOutcome.DELETED
            else -> DeleteOutcome.ABSENT
        }
    }

    @RequiresApi(Build.VERSION_CODES.Q)
    private fun deleteFileInMediaStore(
        folderName: String,
        fileName: String,
    ): Pair<DeleteOutcome, IntentSender?> {
        val ids = mediaIdsInFolder(folderName).filter { id ->
            mediaRowHasName(id, fileName)
        }
        if (ids.isEmpty()) return Pair(DeleteOutcome.ABSENT, null)
        val result = deleteMediaRows(ids)
        val outcome = when {
            result.deleted > 0 -> DeleteOutcome.DELETED
            result.denied > 0 || result.confirmation != null -> DeleteOutcome.DENIED
            else -> DeleteOutcome.ABSENT
        }
        return Pair(outcome, result.confirmation)
    }

    @RequiresApi(Build.VERSION_CODES.Q)
    private fun mediaRowHasName(id: Long, fileName: String): Boolean {
        val uri = ContentUris.withAppendedId(mediaFileCollection(), id)
        return context.contentResolver.query(
            uri,
            arrayOf(MediaStore.MediaColumns.DISPLAY_NAME),
            null,
            null,
            null,
        )?.use { cursor ->
            cursor.moveToFirst() && cursor.getString(0).equals(fileName, ignoreCase = true)
        } ?: false
    }

    private fun deleteFileInLegacy(folderName: String, fileName: String): DeleteOutcome {
        val outcomes = APP_FOLDERS.map { appFolder ->
            val file = File(legacyBase(), "$appFolder/$folderName/$fileName")
            when {
                !file.exists() -> DeleteOutcome.ABSENT
                file.delete() -> DeleteOutcome.DELETED
                else -> DeleteOutcome.DENIED
            }
        }
        return when {
            outcomes.any { it == DeleteOutcome.DENIED } -> DeleteOutcome.DENIED
            outcomes.any { it == DeleteOutcome.DELETED } -> DeleteOutcome.DELETED
            else -> DeleteOutcome.ABSENT
        }
    }

    private fun prettyTreePath(treeUri: Uri): String {
        val documentId = runCatching {
            android.provider.DocumentsContract.getTreeDocumentId(treeUri)
        }.getOrNull()
        if (documentId.isNullOrBlank()) return "folder pilihan"
        val volume = documentId.substringBefore(':', missingDelimiterValue = "")
        val path = documentId.substringAfter(':', missingDelimiterValue = "")
        val root = when (volume.lowercase()) {
            "primary" -> "Penyimpanan internal"
            "home" -> "Beranda"
            else -> "Penyimpanan"
        }
        return if (path.isBlank()) root else "$root/$path"
    }

    private fun isAppFolderName(name: String): Boolean =
        APP_FOLDERS.any { it.equals(name, ignoreCase = true) }

    /** `?` placeholders for an `IN (...)` clause of [count] values. */
    private fun placeholders(count: Int): String = List(count) { "?" }.joinToString(", ")

    /**
     * MediaStore relative paths for one collection folder in both the current and the
     * pre-SaKura app folder. Episodes written before the rename stay visible and
     * deletable, because every read and delete checks the old location too.
     */
    private fun mediaRelativePaths(folderSlug: String): List<String> =
        APP_FOLDERS.flatMap { appFolder ->
            val path = "${Environment.DIRECTORY_DOWNLOADS}/$appFolder/$folderSlug/"
            listOf(path, path.trimEnd('/'))
        }

    /** Parenthesised so it can follow an `AND` without changing precedence. */
    private fun appFolderLikeClause(column: String): String =
        APP_FOLDERS.joinToString(" OR ", prefix = "(", postfix = ")") { "$column LIKE ?" }

    private fun appFolderLikeArgs(): Array<String> =
        APP_FOLDERS.map { appFolder -> "%/$appFolder/%" }.toTypedArray()

    private fun isSafeName(value: String): Boolean =
        value.isNotBlank() &&
            !value.contains('/') &&
            !value.contains('\\') &&
            !value.contains("..")

    private fun saveToTree(
        partFile: File,
        treeUri: Uri,
        animeSlug: String,
        fileName: String,
    ): Boolean {
        val tree = DocumentFile.fromTreeUri(context, treeUri) ?: return false
        val directory = tree.findFile(animeSlug)?.takeIf { it.isDirectory }
            ?: tree.createDirectory(animeSlug)
            ?: return false

        // Write the new file completely before touching the previous one. The old
        // episode is only moved aside once the replacement is verified on disk.
        // Keep the original extension on both names so providers that derive the
        // extension from the MIME type do not append another one on rename.
        val tempName = pendingName(fileName)
        directory.findFile(tempName)?.delete()
        val temp = directory.createFile(MimeTypes.forFile(fileName), tempName) ?: return false
        val copied = try {
            val output = context.contentResolver.openOutputStream(temp.uri)
            if (output == null) {
                false
            } else {
                output.use { out ->
                    partFile.inputStream().use { input ->
                        input.copyTo(out, BUFFER_SIZE)
                    }
                    out.flush()
                }
                temp.length() == partFile.length()
            }
        } catch (_: Exception) {
            false
        }
        if (!copied) {
            runCatching { temp.delete() }
            return false
        }

        val existing = directory.findFile(fileName)
        if (existing != null && !existing.isFile) {
            runCatching { temp.delete() }
            return false
        }
        val backup = backupName(fileName)
        if (existing != null) {
            directory.findFile(backup)?.delete()
            if (!existing.renameTo(backup)) {
                runCatching { temp.delete() }
                return false
            }
        }
        if (!temp.renameTo(fileName)) {
            if (existing != null) {
                directory.findFile(backup)?.renameTo(fileName)
            }
            runCatching { temp.delete() }
            return false
        }
        if (existing != null) {
            runCatching { directory.findFile(backup)?.delete() }
        }
        return true
    }

    private fun existsInTree(
        treeUri: Uri,
        animeSlug: String,
        fileName: String,
        size: Long,
    ): Boolean {
        val tree = DocumentFile.fromTreeUri(context, treeUri) ?: return false
        val file = findTreeFile(tree, animeSlug, fileName) ?: return false
        return file.isFile && file.length() == size
    }

    private fun findInTree(
        treeUri: Uri,
        animeSlug: String,
        fileName: String,
    ): Uri? {
        val tree = DocumentFile.fromTreeUri(context, treeUri) ?: return null
        return findTreeFile(tree, animeSlug, fileName)?.takeIf { it.isFile }?.uri
    }

    /**
     * The tree may be the download root (`Download/SaKura`) or its parent
     * (`Download`), where the app folder is one level deeper. Both layouts exist in
     * Koleksi, so provenance checks and deletions must look in both as well.
     */
    private fun treeCollectionDirectories(
        tree: DocumentFile,
        folderName: String,
    ): List<DocumentFile> {
        val direct = tree.findFile(folderName)?.takeIf { it.isDirectory }
        val nested = APP_FOLDERS.mapNotNull { appFolder ->
            tree.findFile(appFolder)?.takeIf { it.isDirectory }
                ?.findFile(folderName)?.takeIf { it.isDirectory }
        }
        return (listOfNotNull(direct) + nested).distinctBy { it.uri }
    }

    private fun findTreeFile(
        tree: DocumentFile,
        folderName: String,
        fileName: String,
    ): DocumentFile? {
        for (directory in treeCollectionDirectories(tree, folderName)) {
            val file = directory.findFile(fileName)
            if (file != null) return file
        }
        return null
    }

    private fun treeFileLength(
        treeUri: Uri,
        folderName: String,
        fileName: String,
    ): Long? {
        val tree = DocumentFile.fromTreeUri(context, treeUri) ?: return null
        return findTreeFile(tree, folderName, fileName)?.takeIf { it.isFile }?.length()
    }

    @androidx.annotation.RequiresApi(Build.VERSION_CODES.Q)
    private fun findInMediaStore(animeSlug: String, fileName: String): Uri? {
        val relativePaths = mediaRelativePaths(animeSlug)
        val projection = arrayOf(MediaStore.MediaColumns._ID)
        val selection = "${MediaStore.MediaColumns.DISPLAY_NAME}=? AND " +
            "${MediaStore.MediaColumns.RELATIVE_PATH} IN (${placeholders(relativePaths.size)})"
        return context.contentResolver.query(
            mediaFileCollection(),
            projection,
            selection,
            arrayOf(fileName, *relativePaths.toTypedArray()),
            null,
        )?.use { cursor ->
            if (cursor.moveToFirst()) {
                ContentUris.withAppendedId(mediaFileCollection(), cursor.getLong(0))
            } else {
                null
            }
        }
    }

    /**
     * Reads the MediaStore row for a legacy candidate. `OWNER_PACKAGE_NAME` is the
     * strongest proof: it stays on rows written by an earlier installation of this
     * same package. Some providers reject that column, so the query is retried
     * without it and then falls back to the app folder plus generated name pattern.
     */
    @androidx.annotation.RequiresApi(Build.VERSION_CODES.Q)
    private fun mediaStoreProvenance(
        folderName: String,
        fileName: String,
        size: Long,
        namedLikeDownload: Boolean,
    ): LegacyDownloadCheck? = runCatching {
        queryMediaStoreProvenance(
            folderName = folderName,
            fileName = fileName,
            size = size,
            namedLikeDownload = namedLikeDownload,
            includeOwner = true,
        )
    }.getOrElse { error ->
        Log.w(TAG, "OWNER_PACKAGE_NAME query unavailable, retrying without it", error)
        queryMediaStoreProvenance(
            folderName = folderName,
            fileName = fileName,
            size = size,
            namedLikeDownload = namedLikeDownload,
            includeOwner = false,
        )
    }

    @androidx.annotation.RequiresApi(Build.VERSION_CODES.Q)
    private fun queryMediaStoreProvenance(
        folderName: String,
        fileName: String,
        size: Long,
        namedLikeDownload: Boolean,
        includeOwner: Boolean,
    ): LegacyDownloadCheck? {
        val relativePaths = mediaRelativePaths(folderName)
        val projection = buildList {
            add(MediaStore.MediaColumns.SIZE)
            if (includeOwner) add(MediaStore.MediaColumns.OWNER_PACKAGE_NAME)
        }.toTypedArray()
        val selection = "${MediaStore.MediaColumns.DISPLAY_NAME}=? AND " +
            "${MediaStore.MediaColumns.RELATIVE_PATH} IN (${placeholders(relativePaths.size)}) AND " +
            "${MediaStore.MediaColumns.IS_PENDING}=0"
        var rowFound = false
        context.contentResolver.query(
            mediaFileCollection(),
            projection,
            selection,
            arrayOf(fileName, *relativePaths.toTypedArray()),
            null,
        )?.use { cursor ->
            val sizeIndex = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns.SIZE)
            val ownerIndex = if (includeOwner) {
                cursor.getColumnIndex(MediaStore.MediaColumns.OWNER_PACKAGE_NAME)
            } else {
                -1
            }
            while (cursor.moveToNext()) {
                rowFound = true
                val storedSize = if (cursor.isNull(sizeIndex)) 0L else cursor.getLong(sizeIndex)
                if (storedSize != size) continue
                val owner = if (ownerIndex >= 0) cursor.getString(ownerIndex) else null
                return when {
                    owner == context.packageName -> LegacyDownloadCheck.Accepted(
                        "MediaStore dengan pemilik paket aplikasi",
                    )

                    namedLikeDownload -> LegacyDownloadCheck.Accepted(
                        "folder Download/SaKura dengan pola nama unduhan aplikasi",
                    )

                    else -> LegacyDownloadCheck.Rejected(
                        "file di folder Download/SaKura tidak memakai pola nama unduhan " +
                            "dan pemilik MediaStore tidak cocok",
                    )
                }
            }
        }
        return if (rowFound) {
            LegacyDownloadCheck.Rejected(
                "ukuran file di MediaStore berbeda dari yang terbaca di Koleksi",
            )
        } else {
            null
        }
    }

    private data class MediaRow(
        val id: Long,
        val displayName: String?,
    )

    private fun pendingName(fileName: String): String = ".pending-$fileName"

    private fun backupName(fileName: String): String = ".backup-$fileName"

    private fun backupName(fileName: String, rowId: Long): String = ".backup-$rowId-$fileName"

    @RequiresApi(Build.VERSION_CODES.Q)
    private fun saveToMediaStore(
        partFile: File,
        animeSlug: String,
        fileName: String,
    ): Boolean {
        val resolver = context.contentResolver
        val relativePath = "${Environment.DIRECTORY_DOWNLOADS}/$APP_FOLDER/$animeSlug/"
        val tempName = ".pending-${System.nanoTime()}-$fileName"
        val values = ContentValues().apply {
            put(MediaStore.Downloads.DISPLAY_NAME, tempName)
            put(MediaStore.Downloads.MIME_TYPE, MimeTypes.forFile(fileName))
            put(MediaStore.Downloads.RELATIVE_PATH, relativePath)
            put(MediaStore.Downloads.IS_PENDING, 1)
        }
        val newUri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
            ?: return false

        val copied = try {
            var bytes = 0L
            val output = resolver.openOutputStream(newUri)
                ?: throw IOException("Tidak dapat membuka file tujuan")
            output.use { out ->
                partFile.inputStream().use { input ->
                    val buffer = ByteArray(BUFFER_SIZE)
                    while (true) {
                        val read = input.read(buffer)
                        if (read == -1) break
                        out.write(buffer, 0, read)
                        bytes += read
                    }
                }
                out.flush()
            }
            bytes == partFile.length()
        } catch (_: Exception) {
            false
        }
        if (!copied) {
            runCatching { resolver.delete(newUri, null, null) }
            return false
        }

        val newId = runCatching { ContentUris.parseId(newUri) }.getOrDefault(-1L)
        val oldRows = findMediaRows(fileName, mediaRelativePaths(animeSlug))
            .filter { row -> row.id != newId }
        val backedUp = mutableListOf<MediaRow>()
        for (row in oldRows) {
            val backup = backupName(fileName, row.id)
            val updated = runCatching {
                resolver.update(
                    ContentUris.withAppendedId(mediaFileCollection(), row.id),
                    ContentValues().apply { put(MediaStore.Downloads.DISPLAY_NAME, backup) },
                    null,
                    null,
                )
            }.getOrDefault(0)
            if (updated <= 0) {
                restoreMediaNames(backedUp)
                runCatching { resolver.delete(newUri, null, null) }
                return false
            }
            backedUp += row
        }

        val published = runCatching {
            resolver.update(
                newUri,
                ContentValues().apply {
                    put(MediaStore.Downloads.DISPLAY_NAME, fileName)
                    put(MediaStore.Downloads.IS_PENDING, 0)
                },
                null,
                null,
            )
        }.getOrDefault(0) > 0
        if (!published) {
            restoreMediaNames(backedUp)
            runCatching { resolver.delete(newUri, null, null) }
            return false
        }
        for (row in backedUp) {
            runCatching {
                resolver.delete(
                    ContentUris.withAppendedId(mediaFileCollection(), row.id),
                    null,
                    null,
                )
            }
        }
        return true
    }

    @RequiresApi(Build.VERSION_CODES.Q)
    private fun restoreMediaNames(rows: List<MediaRow>) {
        for (row in rows) {
            val original = row.displayName ?: continue
            runCatching {
                context.contentResolver.update(
                    ContentUris.withAppendedId(mediaFileCollection(), row.id),
                    ContentValues().apply {
                        put(MediaStore.Downloads.DISPLAY_NAME, original)
                    },
                    null,
                    null,
                )
            }
        }
    }

    @RequiresApi(Build.VERSION_CODES.Q)
    private fun findMediaRows(fileName: String, relativePaths: List<String>): List<MediaRow> {
        val collection = mediaFileCollection()
        val projection = arrayOf(
            MediaStore.MediaColumns._ID,
            MediaStore.MediaColumns.DISPLAY_NAME,
        )
        val selection = "${MediaStore.MediaColumns.DISPLAY_NAME}=? AND " +
            "${MediaStore.MediaColumns.RELATIVE_PATH} IN (${placeholders(relativePaths.size)})"
        val rows = mutableListOf<MediaRow>()
        context.contentResolver.query(
            collection,
            projection,
            selection,
            arrayOf(fileName, *relativePaths.toTypedArray()),
            null,
        )?.use { cursor ->
            val idIndex = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns._ID)
            val nameIndex = cursor.getColumnIndex(MediaStore.MediaColumns.DISPLAY_NAME)
            while (cursor.moveToNext()) {
                rows += MediaRow(
                    id = cursor.getLong(idIndex),
                    displayName = if (nameIndex >= 0) cursor.getString(nameIndex) else null,
                )
            }
        }
        return rows
    }

    @androidx.annotation.RequiresApi(Build.VERSION_CODES.Q)
    private fun existsInMediaStore(
        animeSlug: String,
        fileName: String,
        size: Long,
    ): Boolean {
        val relativePaths = mediaRelativePaths(animeSlug)
        val projection = arrayOf(MediaStore.MediaColumns.SIZE)
        val selection = "${MediaStore.MediaColumns.DISPLAY_NAME}=? AND " +
            "${MediaStore.MediaColumns.RELATIVE_PATH} IN (${placeholders(relativePaths.size)})"
        return context.contentResolver.query(
            mediaFileCollection(),
            projection,
            selection,
            arrayOf(fileName, *relativePaths.toTypedArray()),
            null,
        )?.use { cursor ->
            cursor.moveToFirst() && cursor.getLong(0) == size
        } ?: false
    }

    private fun saveToLegacyFolder(
        partFile: File,
        animeSlug: String,
        fileName: String,
    ): Boolean {
        val directory = File(legacyBase(), "$APP_FOLDER/$animeSlug").apply { mkdirs() }
        if (!directory.isDirectory) return false
        val target = File(directory, fileName)
        val temp = File(directory, pendingName(fileName))
        val backup = File(directory, backupName(fileName))
        temp.delete()
        val copied = try {
            FileOutputStream(temp).use { output ->
                partFile.inputStream().use { input ->
                    input.copyTo(output, BUFFER_SIZE)
                }
                output.flush()
                runCatching { output.fd.sync() }
            }
            temp.length() == partFile.length()
        } catch (_: Exception) {
            false
        }
        if (!copied) {
            temp.delete()
            return false
        }
        if (target.exists()) {
            backup.delete()
            if (!target.isFile || !target.renameTo(backup)) {
                temp.delete()
                return false
            }
        }
        if (!temp.renameTo(target)) {
            if (backup.exists()) runCatching { backup.renameTo(target) }
            temp.delete()
            return false
        }
        runCatching { backup.delete() }
        return target.length() == partFile.length()
    }

    private fun legacyBase(): File =
        legacyPublicBase()
            ?: context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS)
            ?: context.filesDir

    /**
     * Public Download folder while Android 10 legacy storage is active.
     *
     * The manifest opts into `requestLegacyExternalStorage`, so on Android 10 the app is
     * treated as a classic storage app: `java.io.File` can read and delete
     * `Download/SaKura` directly and MediaStore stops hiding rows written by an
     * earlier installation. Adding a new <external-path entry> to `file_paths.xml` keeps
     * sharing/opening those files working through FileProvider.
     */
    private fun legacyPublicBase(): File? =
        if (hasLegacyStorageAccess()) {
            Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
        } else {
            null
        }

    /**
     * Whether the app can touch `Download/SaKura` with plain File APIs.
     *
     * Android 10 only. It needs both the legacy opt-in from the manifest and the runtime
     * storage permission; when it returns true the delete path no longer needs a SAF
     * folder pick, so Koleksi can stop asking for one. Android 11+ ignores the flag and
     * keeps using MediaStore with a system confirmation dialog.
     */
    fun hasLegacyStorageAccess(): Boolean {
        if (Build.VERSION.SDK_INT != Build.VERSION_CODES.Q) return false
        val legacy = Environment.isExternalStorageLegacy()
        val granted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.WRITE_EXTERNAL_STORAGE,
        ) == PackageManager.PERMISSION_GRANTED
        val access = legacy && granted
        Log.d(TAG, "legacy storage legacy=$legacy writeGranted=$granted access=$access")
        return access
    }

    /** One episode in every app folder; the old one still holds pre-rename files. */
    private fun legacyFiles(animeSlug: String, fileName: String): List<File> =
        APP_FOLDERS.map { appFolder ->
            File(legacyBase(), "$appFolder/$animeSlug/$fileName")
        }

    private fun legacyUri(animeSlug: String, fileName: String): Uri? {
        val file = legacyFiles(animeSlug, fileName).firstOrNull { it.isFile } ?: return null
        // A legacy-storage file sits in public Download, which only resolves when
        // file_paths.xml covers that root; return null instead of throwing when it does not.
        return runCatching {
            FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                file,
            )
        }.getOrNull()
    }

    private companion object {
        const val TAG = "StorageWriter"
        const val BUFFER_SIZE = 64 * 1024
        /** Sub folder created under the public Download directory for the collection. */
        const val APP_FOLDER = "SaKura"

        /**
         * Folder used before the rebrand. New downloads go to [APP_FOLDER], but this
         * one is still scanned, opened and deleted so old episodes never vanish from
         * Koleksi and no user file has to be moved.
         */
        const val LEGACY_APP_FOLDER = "SamehadakuDL"

        val APP_FOLDERS = listOf(APP_FOLDER, LEGACY_APP_FOLDER)
    }
}
