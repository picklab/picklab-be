package picklab.backend.file.infrastructure

import org.springframework.beans.factory.annotation.Value
import org.springframework.stereotype.Service
import picklab.backend.common.model.BusinessException
import picklab.backend.common.model.ErrorCode
import picklab.backend.common.util.logger
import picklab.backend.file.application.FileStoragePort
import picklab.backend.file.application.StoredFileContent
import picklab.backend.file.application.StoredFileDownload
import software.amazon.awssdk.core.exception.SdkClientException
import software.amazon.awssdk.services.s3.S3Client
import software.amazon.awssdk.services.s3.model.CopyObjectRequest
import software.amazon.awssdk.services.s3.model.DeleteObjectRequest
import software.amazon.awssdk.services.s3.model.GetObjectRequest
import software.amazon.awssdk.services.s3.model.HeadObjectRequest
import software.amazon.awssdk.services.s3.model.ListObjectsV2Request
import software.amazon.awssdk.services.s3.model.PutObjectRequest
import software.amazon.awssdk.services.s3.model.S3Exception
import software.amazon.awssdk.services.s3.presigner.S3Presigner
import software.amazon.awssdk.services.s3.presigner.model.GetObjectPresignRequest
import software.amazon.awssdk.services.s3.presigner.model.PutObjectPresignRequest
import java.time.Duration

@Service
class OciObjectStorageAdapter(
    private val presigner: S3Presigner,
    private val s3client: S3Client,
    @Value("\${oci.cloud.end-point}")
    private val endPoint: String,
    @Value("\${oci.storage.bucket-name}")
    private val bucketName: String,
) : FileStoragePort {
    val logger = logger()

    override fun generateUploadPresignedUrl(
        contentType: String,
        key: String,
        fileSize: Long,
    ): String {
        val putObjectRequest =
            PutObjectRequest
                .builder()
                .bucket(bucketName)
                .key(key)
                .contentType(contentType)
                // OCI가 ACL을 지원하지 않을 수 있어서 ACL 제거.
                .build()

        val presignRequest =
            PutObjectPresignRequest
                .builder()
                .signatureDuration(Duration.ofMinutes(10))
                .putObjectRequest(putObjectRequest)
                .build()

        val presignedRequest = presigner.presignPutObject(presignRequest)

        return presignedRequest.url().toString()
    }

    override fun verifyTempFileExists(key: String) {
        headObject(key)
    }

    override fun getDownload(key: String): StoredFileDownload {
        val metadata = headObject(key)
        val request =
            GetObjectRequest
                .builder()
                .bucket(bucketName)
                .key(key)
                .build()
        val presignRequest =
            GetObjectPresignRequest
                .builder()
                .signatureDuration(Duration.ofMinutes(10))
                .getObjectRequest(request)
                .build()
        return StoredFileDownload(
            url = presigner.presignGetObject(presignRequest).url().toString(),
            contentType = metadata.contentType(),
            size = metadata.contentLength(),
        )
    }

    override fun openFile(key: String): StoredFileContent =
        try {
            val stream =
                s3client.getObject(
                    GetObjectRequest
                        .builder()
                        .bucket(bucketName)
                        .key(key)
                        .build(),
                )
            StoredFileContent(stream, stream.response().contentType(), stream.response().contentLength())
        } catch (e: S3Exception) {
            if (e.statusCode() == 404) throw BusinessException(ErrorCode.FILE_NOT_FOUND)
            throw BusinessException(ErrorCode.INTERNAL_SERVER_ERROR)
        } catch (_: SdkClientException) {
            throw BusinessException(ErrorCode.INTERNAL_SERVER_ERROR)
        }

    private fun headObject(key: String) =
        try {
            val headObjectRequest =
                HeadObjectRequest
                    .builder()
                    .bucket(bucketName)
                    .key(key)
                    .build()

            s3client.headObject(headObjectRequest)
        } catch (e: S3Exception) {
            if (e.statusCode() == 404) {
                throw BusinessException(ErrorCode.FILE_NOT_FOUND)
            }
            throw BusinessException(ErrorCode.INTERNAL_SERVER_ERROR)
        } catch (e: SdkClientException) {
            throw BusinessException(ErrorCode.INTERNAL_SERVER_ERROR)
        }

    override fun moveTempFileToPermanent(key: String): String = "$endPoint/$bucketName/${moveTempFileToPermanentKey(key)}"

    override fun moveTempFileToPermanentKey(key: String): String {
        val permanentKey = key.removePrefix("temp/")

        try {
            val copyRequest =
                CopyObjectRequest
                    .builder()
                    .sourceBucket(bucketName)
                    .sourceKey(key)
                    .destinationBucket(bucketName)
                    .destinationKey(permanentKey)
                    // OCI가 ACL을 지원하지 않을 수 있어서 ACL 제거.
                    .build()

            s3client.copyObject(copyRequest)

            deleteFile(key)

            return permanentKey
        } catch (e: Exception) {
            throw BusinessException(ErrorCode.INTERNAL_SERVER_ERROR)
        }
    }

    override fun deleteFile(key: String) {
        try {
            val deleteRequest =
                DeleteObjectRequest
                    .builder()
                    .bucket(bucketName)
                    .key(key)
                    .build()

            s3client.deleteObject(deleteRequest)
        } catch (e: Exception) {
            throw BusinessException(ErrorCode.INTERNAL_SERVER_ERROR)
        }
    }

    override fun listObjectKeys(prefix: String): List<String> {
        try {
            val listRequest =
                ListObjectsV2Request
                    .builder()
                    .bucket(bucketName)
                    .prefix(prefix)
                    .build()

            val response = s3client.listObjectsV2(listRequest)
            return response.contents().map { it.key() }
        } catch (e: Exception) {
            throw BusinessException(ErrorCode.INTERNAL_SERVER_ERROR)
        }
    }

    override fun moveValidTempFilesToPermanent(
        requestedKeys: List<String>,
        availableKeys: List<String>,
    ): List<String> {
        val validKeys = requestedKeys.filter { it in availableKeys }
        val movedUrls = mutableListOf<String>()

        validKeys.forEach { key ->
            try {
                val url = moveTempFileToPermanent(key)
                movedUrls.add(url)
            } catch (e: Exception) {
                logger.warn("파일 이동 실패 $key: ${e.message}")
            }
        }

        return movedUrls
    }
}
