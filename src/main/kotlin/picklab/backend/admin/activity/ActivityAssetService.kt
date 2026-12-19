package picklab.backend.admin.activity

import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import picklab.backend.activity.application.mapper.activityAssetKeyPattern
import picklab.backend.activity.application.mapper.isActivityAssetKey
import picklab.backend.activity.domain.repository.ActivityRepository
import picklab.backend.activity.domain.repository.ActivityUploadFileRepository
import picklab.backend.common.model.BusinessException
import picklab.backend.common.model.ErrorCode
import picklab.backend.file.application.FileStoragePort
import picklab.backend.file.application.FileValidator
import picklab.backend.file.application.StoredFileContent
import java.util.UUID

@Service
class ActivityAssetService(
    private val storage: FileStoragePort,
    private val validator: FileValidator,
    private val activities: ActivityRepository,
    private val activityFiles: ActivityUploadFileRepository,
) {
    fun prepare(
        adminId: Long,
        request: ActivityAssetUploadRequest,
    ): ActivityAssetUpload {
        val contentType = contentType(request.kind, request.fileName)
        validator.validateFileSize(request.fileSize)
        val extension = request.fileName.substringAfterLast('.').lowercase()
        val fileName = "${UUID.randomUUID()}.$extension"
        val asset = ActivityAssetPath(adminId, request.kind, fileName)
        val key = "temp/${asset.objectKey}"
        return ActivityAssetUpload(
            presignedUrl = storage.generateUploadPresignedUrl(contentType, key, request.fileSize),
            objectKey = key,
            contentType = contentType,
        )
    }

    fun complete(
        adminId: Long,
        key: String,
    ): ActivityAssetConfirmation {
        val asset = ActivityAssetPath.fromTemporaryKey(key)
        if (asset.adminId != adminId) throw BusinessException(ErrorCode.FORBIDDEN)

        val upload =
            try {
                storage.getDownload(key)
            } catch (e: BusinessException) {
                if (e.errorCode == ErrorCode.FILE_NOT_FOUND) return preview(asset.objectKey)
                throw e
            }
        validator.validateFileSize(upload.size)
        if (upload.size == 0L || upload.contentType != contentType(asset.kind, asset.fileName)) {
            throw BusinessException(ErrorCode.INVALID_INPUT_VALUE)
        }
        storage.moveTempFileToPermanentKey(key)
        return ActivityAssetConfirmation(asset.objectKey, storage.getDownload(asset.objectKey).url)
    }

    fun validateAttachments(form: AdminActivityForm) {
        form.thumbnailUrl?.let { validateManagedFile(it, ActivityAssetKind.POSTER) }
        form.uploadFiles.forEach { validateManagedFile(it.url, ActivityAssetKind.FORM) }
    }

    fun preview(objectKey: String): ActivityAssetConfirmation {
        val asset = ActivityAssetPath.parse(objectKey)
        return ActivityAssetConfirmation(asset.objectKey, storage.getDownload(asset.objectKey).url)
    }

    @Transactional(readOnly = true)
    fun openPublic(asset: ActivityAssetPath): StoredFileContent {
        val visible =
            when (asset.kind) {
                ActivityAssetKind.POSTER -> activities.existsByActivityThumbnailUrlAndVisibleTrue(asset.objectKey)
                ActivityAssetKind.FORM -> activityFiles.existsVisibleFile(asset.objectKey)
            }
        if (!visible) throw BusinessException(ErrorCode.FILE_NOT_FOUND)
        return storage.openFile(asset.objectKey)
    }

    private fun validateManagedFile(
        url: String,
        kind: ActivityAssetKind,
    ) {
        if (!isActivityAssetKey(url)) return
        val asset = ActivityAssetPath.parse(url)
        if (asset.kind != kind) throw BusinessException(ErrorCode.INVALID_INPUT_VALUE)
        storage.getDownload(asset.objectKey)
    }

    private fun contentType(
        kind: ActivityAssetKind,
        fileName: String,
    ): String {
        val contentType = validator.validateExtensionAndResolveContentType(fileName)
        if (kind == ActivityAssetKind.POSTER && contentType !in setOf("image/jpeg", "image/png", "image/gif")) {
            throw BusinessException(ErrorCode.UNSUPPORTED_FILE_EXTENSION)
        }
        return contentType
    }
}

data class ActivityAssetPath(
    val adminId: Long,
    val kind: ActivityAssetKind,
    val fileName: String,
) {
    val objectKey: String get() = "activity/$adminId/${kind.name.lowercase()}/$fileName"

    companion object {
        fun parse(value: String): ActivityAssetPath {
            val result = activityAssetKeyPattern.matchEntire(value) ?: throw BusinessException(ErrorCode.FILE_NOT_FOUND)
            val adminId = result.groupValues[1].toLongOrNull() ?: throw BusinessException(ErrorCode.FILE_NOT_FOUND)
            return ActivityAssetPath(adminId, ActivityAssetKind.valueOf(result.groupValues[2].uppercase()), result.groupValues[3])
        }

        fun fromTemporaryKey(key: String): ActivityAssetPath {
            if (!key.startsWith("temp/")) throw BusinessException(ErrorCode.INVALID_INPUT_VALUE)
            return parse(key.removePrefix("temp/"))
        }
    }
}
