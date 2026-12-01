package com.example.data

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.DocumentsContract
import java.io.ByteArrayOutputStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

sealed class FolderReadResult {
    data object NotFound : FolderReadResult()
    data object PermissionLost : FolderReadResult()
    data class Loaded(
        val snapshot: FolderSyncSnapshot,
        val lastModifiedMillis: Long,
        val recoveredFromBackup: Boolean,
    ) : FolderReadResult()

    data class Corrupt(val reason: String) : FolderReadResult()
}

private data class ChildDocumentInfo(
    val documentId: String,
    val displayName: String,
    val lastModifiedMillis: Long,
    val sizeBytes: Long,
)

/**
 * 零第三方依赖的 SAF 本地文件夹读写存储层（基于 Android 原生 DocumentsContract）。
 * - 仅读写用户通过系统文件夹选择器（OpenDocumentTree）显式授权的单一目录。
 * - 采用双份滚动安全落盘：覆写 `it_jp_cards_sync_latest.json` 前，先将旧版有效快照备份为
 *   `it_jp_cards_sync_prev.json`；若主文件受损，读取时自动回退至上一份备份。
 */
class LocalFolderSyncStorage(context: Context) {

    private val appContext = context.applicationContext
    private val contentResolver = appContext.contentResolver

    fun takeFolderPermission(treeUri: Uri): Result<String> = runCatching {
        val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
        contentResolver.takePersistableUriPermission(treeUri, flags)
        resolveFolderDisplayName(treeUri)
    }

    fun releaseFolderPermission(treeUri: Uri) {
        runCatching {
            val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
            contentResolver.releasePersistableUriPermission(treeUri, flags)
        }
    }

    fun hasValidPermission(treeUri: Uri): Boolean {
        val persisted = runCatching {
            contentResolver.persistedUriPermissions.any { perm ->
                perm.uri == treeUri && perm.isReadPermission && perm.isWritePermission
            }
        }.getOrDefault(false)
        if (!persisted) return false
        return runCatching {
            val treeDocId = DocumentsContract.getTreeDocumentId(treeUri)
            val rootDocUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, treeDocId)
            contentResolver.query(
                rootDocUri,
                arrayOf(DocumentsContract.Document.COLUMN_DOCUMENT_ID),
                null,
                null,
                null,
            )?.use { cursor ->
                cursor.moveToFirst()
            } ?: false
        }.getOrDefault(false)
    }

    fun resolveFolderDisplayName(treeUri: Uri): String {
        val treeDocId = runCatching { DocumentsContract.getTreeDocumentId(treeUri) }.getOrNull().orEmpty()
        if (treeDocId.isNotBlank()) {
            val cleaned = treeDocId
                .substringAfter(':', treeDocId)
                .trim('/')
            if (cleaned.isNotBlank()) {
                return cleaned
            }
        }
        val queried = runCatching {
            val rootDocId = DocumentsContract.getTreeDocumentId(treeUri)
            val rootDocUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, rootDocId)
            contentResolver.query(
                rootDocUri,
                arrayOf(DocumentsContract.Document.COLUMN_DISPLAY_NAME),
                null,
                null,
                null,
            )?.use { cursor ->
                if (cursor.moveToFirst()) cursor.getString(0)?.trim() else null
            }
        }.getOrNull()
        return queried?.takeIf { it.isNotBlank() } ?: "IT_JP_Cards"
    }

    /**
     * 轻量检查同步目录中主文件的最后修改时间（不读取文件内容），用于切回前台时低开销检测外部同步更新。
     */
    suspend fun peekLatestModifiedMillis(treeUri: Uri): Result<Long?> = withContext(Dispatchers.IO) {
        runCatching {
            if (!hasValidPermission(treeUri)) {
                throw SecurityException("Persisted folder permission is no longer valid")
            }
            val latest = findChildDocument(treeUri, LATEST_FILE_NAME)
            latest?.lastModifiedMillis
        }
    }

    suspend fun readLatestSnapshot(treeUri: Uri): FolderReadResult = withContext(Dispatchers.IO) {
        if (!hasValidPermission(treeUri)) {
            return@withContext FolderReadResult.PermissionLost
        }

        val children = runCatching { listDirectChildren(treeUri) }
            .getOrElse { err ->
                return@withContext if (err is SecurityException) {
                    FolderReadResult.PermissionLost
                } else {
                    FolderReadResult.Corrupt(err.message ?: "Failed to query folder")
                }
            }

        val latestDoc = children.firstOrNull { it.displayName == LATEST_FILE_NAME }
        val prevDoc = children.firstOrNull { it.displayName == PREV_FILE_NAME }

        if (latestDoc == null && prevDoc == null) {
            return@withContext FolderReadResult.NotFound
        }

        var latestFailureReason: String? = null
        if (latestDoc != null) {
            val attempt = readAndDecodeChild(treeUri, latestDoc)
            if (attempt.isSuccess) {
                return@withContext FolderReadResult.Loaded(
                    snapshot = attempt.getOrThrow(),
                    lastModifiedMillis = latestDoc.lastModifiedMillis,
                    recoveredFromBackup = false,
                )
            } else {
                val err = attempt.exceptionOrNull()
                if (err is SecurityException) return@withContext FolderReadResult.PermissionLost
                latestFailureReason = err?.message
            }
        }

        // 主快照缺失或损坏时，自动回退至上一份滚动备份
        if (prevDoc != null) {
            val backupAttempt = readAndDecodeChild(treeUri, prevDoc)
            if (backupAttempt.isSuccess) {
                return@withContext FolderReadResult.Loaded(
                    snapshot = backupAttempt.getOrThrow(),
                    lastModifiedMillis = prevDoc.lastModifiedMillis,
                    recoveredFromBackup = true,
                )
            } else {
                val err = backupAttempt.exceptionOrNull()
                if (err is SecurityException) return@withContext FolderReadResult.PermissionLost
                latestFailureReason = latestFailureReason ?: err?.message
            }
        }

        FolderReadResult.Corrupt(latestFailureReason ?: "Corrupted backup JSON")
    }

    suspend fun writeSnapshotWithBackup(
        treeUri: Uri,
        encodedJson: String,
    ): Result<Long> = withContext(Dispatchers.IO) {
        runCatching {
            if (!hasValidPermission(treeUri)) {
                throw SecurityException("Persisted folder permission is no longer valid")
            }
            val payloadBytes = encodedJson.toByteArray(Charsets.UTF_8)
            if (payloadBytes.size > LocalFolderSyncCodec.MAX_SNAPSHOT_BYTES) {
                throw IllegalArgumentException("Encoded snapshot exceeds size limit")
            }

            val treeDocId = DocumentsContract.getTreeDocumentId(treeUri)
            val parentDocUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, treeDocId)
            val children = listDirectChildren(treeUri)
            val existingLatest = children.firstOrNull { it.displayName == LATEST_FILE_NAME }
            val existingPrev = children.firstOrNull { it.displayName == PREV_FILE_NAME }

            // 1. 覆写主文件前，若旧版主文件存在且可读有效，则先滚动备份到 prev 文件
            if (existingLatest != null && existingLatest.sizeBytes in 2L..LocalFolderSyncCodec.MAX_SNAPSHOT_BYTES.toLong()) {
                val oldText = runCatching {
                    readTextWithLimit(
                        DocumentsContract.buildDocumentUriUsingTree(treeUri, existingLatest.documentId),
                    )
                }.getOrNull()
                if (!oldText.isNullOrBlank() && runCatching { LocalFolderSyncCodec.decodeSnapshot(oldText) }.isSuccess) {
                    val prevUri = existingPrev?.let {
                        DocumentsContract.buildDocumentUriUsingTree(treeUri, it.documentId)
                    } ?: DocumentsContract.createDocument(
                        contentResolver,
                        parentDocUri,
                        JSON_MIME_TYPE,
                        PREV_FILE_NAME,
                    )
                    if (prevUri != null) {
                        runCatching {
                            writeBytesTruncated(prevUri, oldText.toByteArray(Charsets.UTF_8))
                        }
                    }
                }
            }

            // 2. 写入新版主快照
            val latestUri = existingLatest?.let {
                DocumentsContract.buildDocumentUriUsingTree(treeUri, it.documentId)
            } ?: DocumentsContract.createDocument(
                contentResolver,
                parentDocUri,
                JSON_MIME_TYPE,
                LATEST_FILE_NAME,
            ) ?: throw IllegalStateException("Unable to create $LATEST_FILE_NAME in selected folder")

            writeBytesTruncated(latestUri, payloadBytes)

            // 3. 回查真实落盘时间戳，便于前台切回时准确判定是否有外部修改
            val refreshed = runCatching { findChildDocument(treeUri, LATEST_FILE_NAME) }.getOrNull()
            refreshed?.lastModifiedMillis?.takeIf { it > 0L } ?: System.currentTimeMillis()
        }
    }

    private fun readAndDecodeChild(
        treeUri: Uri,
        child: ChildDocumentInfo,
    ): Result<FolderSyncSnapshot> = runCatching {
        if (child.sizeBytes > LocalFolderSyncCodec.MAX_SNAPSHOT_BYTES) {
            throw IllegalArgumentException("Backup file too large (${child.sizeBytes} bytes)")
        }
        val docUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, child.documentId)
        val rawText = readTextWithLimit(docUri)
        LocalFolderSyncCodec.decodeSnapshot(rawText)
    }

    private fun listDirectChildren(treeUri: Uri): List<ChildDocumentInfo> {
        val treeDocId = DocumentsContract.getTreeDocumentId(treeUri)
        val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, treeDocId)
        val projection = arrayOf(
            DocumentsContract.Document.COLUMN_DOCUMENT_ID,
            DocumentsContract.Document.COLUMN_DISPLAY_NAME,
            DocumentsContract.Document.COLUMN_LAST_MODIFIED,
            DocumentsContract.Document.COLUMN_SIZE,
        )
        val result = mutableListOf<ChildDocumentInfo>()
        contentResolver.query(childrenUri, projection, null, null, null)?.use { cursor ->
            val idIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DOCUMENT_ID)
            val nameIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
            val modIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_LAST_MODIFIED)
            val sizeIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_SIZE)
            while (cursor.moveToNext()) {
                val docId = if (idIdx >= 0) cursor.getString(idIdx).orEmpty() else ""
                val name = if (nameIdx >= 0) cursor.getString(nameIdx).orEmpty() else ""
                val modified = if (modIdx >= 0 && !cursor.isNull(modIdx)) cursor.getLong(modIdx) else 0L
                val size = if (sizeIdx >= 0 && !cursor.isNull(sizeIdx)) cursor.getLong(sizeIdx) else 0L
                if (docId.isNotEmpty() && name.isNotEmpty()) {
                    result.add(
                        ChildDocumentInfo(
                            documentId = docId,
                            displayName = name,
                            lastModifiedMillis = modified,
                            sizeBytes = size,
                        ),
                    )
                }
            }
        }
        return result
    }

    private fun findChildDocument(treeUri: Uri, fileName: String): ChildDocumentInfo? {
        return listDirectChildren(treeUri).firstOrNull { it.displayName == fileName }
    }

    private fun readTextWithLimit(docUri: Uri): String {
        val input = contentResolver.openInputStream(docUri)
            ?: throw IllegalStateException("Cannot open input stream for $docUri")
        return input.use { stream ->
            val out = ByteArrayOutputStream()
            val buffer = ByteArray(16 * 1024)
            var total = 0
            while (true) {
                val read = stream.read(buffer)
                if (read <= 0) break
                total += read
                if (total > LocalFolderSyncCodec.MAX_SNAPSHOT_BYTES) {
                    throw IllegalArgumentException("Backup file exceeds 15 MB safety limit")
                }
                out.write(buffer, 0, read)
            }
            out.toString(Charsets.UTF_8.name())
        }
    }

    private fun writeBytesTruncated(docUri: Uri, bytes: ByteArray) {
        val output = runCatching {
            contentResolver.openOutputStream(docUri, "wt")
        }.getOrNull() ?: contentResolver.openOutputStream(docUri, "w")
            ?: throw IllegalStateException("Cannot open output stream for $docUri")
        output.use { stream ->
            stream.write(bytes)
            stream.flush()
        }
    }

    companion object {
        const val LATEST_FILE_NAME = "it_jp_cards_sync_latest.json"
        const val PREV_FILE_NAME = "it_jp_cards_sync_prev.json"
        private const val JSON_MIME_TYPE = "application/json"
    }
}
