package picklab.backend.admin.activity

import org.springframework.core.io.InputStreamResource
import org.springframework.http.CacheControl
import org.springframework.http.ContentDisposition
import org.springframework.http.HttpHeaders
import org.springframework.http.MediaType
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.RestController

@RestController
class ActivityPublicAssetController(
    private val files: ActivityAssetService,
) {
    @GetMapping("/v1/activity-files/{adminId}/{kind}/{fileName}")
    fun download(
        @PathVariable adminId: Long,
        @PathVariable kind: String,
        @PathVariable fileName: String,
    ): ResponseEntity<InputStreamResource> {
        val asset = ActivityAssetPath.parse("activity/$adminId/$kind/$fileName")
        val content = files.openPublic(asset)
        val contentType =
            if (asset.kind == ActivityAssetKind.POSTER) {
                when (content.contentType) {
                    "image/jpeg" -> MediaType.IMAGE_JPEG
                    "image/png" -> MediaType.IMAGE_PNG
                    "image/gif" -> MediaType.IMAGE_GIF
                    else -> MediaType.APPLICATION_OCTET_STREAM
                }
            } else {
                MediaType.APPLICATION_OCTET_STREAM
            }

        val response =
            ResponseEntity
                .ok()
                .cacheControl(CacheControl.noStore())
                .contentType(contentType)
                .contentLength(content.size)
        if (asset.kind == ActivityAssetKind.FORM) {
            val disposition = ContentDisposition.attachment().filename(asset.fileName).build()
            response.header(HttpHeaders.CONTENT_DISPOSITION, disposition.toString())
        }
        return response.body(InputStreamResource(content.stream))
    }
}
