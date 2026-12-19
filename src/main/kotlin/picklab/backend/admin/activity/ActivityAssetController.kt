package picklab.backend.admin.activity

import jakarta.validation.Valid
import jakarta.validation.constraints.Min
import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.Size
import org.springframework.http.CacheControl
import org.springframework.http.ResponseEntity
import org.springframework.security.core.annotation.AuthenticationPrincipal
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController
import picklab.backend.admin.auth.AdminPrincipal
import picklab.backend.common.model.ResponseWrapper
import picklab.backend.common.model.SuccessCode

@RestController
@RequestMapping("/v1/admin/activities/uploads")
class ActivityAssetController(
    private val files: ActivityAssetService,
) {
    @PostMapping("/preview")
    fun preview(
        @Valid @RequestBody request: ActivityAssetCompletion,
    ): ResponseEntity<ResponseWrapper<ActivityAssetConfirmation>> =
        ResponseEntity
            .ok()
            .cacheControl(CacheControl.noStore())
            .body(ResponseWrapper.success(SuccessCode.GET_PRESIGNED_URL, files.preview(request.objectKey)))

    @PostMapping
    fun prepare(
        @AuthenticationPrincipal admin: AdminPrincipal,
        @Valid @RequestBody request: ActivityAssetUploadRequest,
    ): ResponseWrapper<ActivityAssetUpload> = ResponseWrapper.success(SuccessCode.GET_PRESIGNED_URL, files.prepare(admin.id, request))

    @PostMapping("/complete")
    fun complete(
        @AuthenticationPrincipal admin: AdminPrincipal,
        @Valid @RequestBody request: ActivityAssetCompletion,
    ): ResponseEntity<ResponseWrapper<ActivityAssetConfirmation>> =
        ResponseEntity
            .ok()
            .cacheControl(CacheControl.noStore())
            .body(ResponseWrapper.success(SuccessCode.GET_PRESIGNED_URL, files.complete(admin.id, request.objectKey)))
}

data class ActivityAssetUploadRequest(
    val kind: ActivityAssetKind,
    @field:NotBlank
    @field:Size(max = 255)
    val fileName: String,
    @field:Min(1)
    val fileSize: Long,
)

data class ActivityAssetCompletion(
    @field:NotBlank
    @field:Size(max = 255)
    val objectKey: String,
)

data class ActivityAssetUpload(
    val presignedUrl: String,
    val objectKey: String,
    val contentType: String,
)

data class ActivityAssetConfirmation(
    val objectKey: String,
    val previewUrl: String,
)

enum class ActivityAssetKind {
    POSTER,
    FORM,
}
