package picklab.backend.admin.activity

import io.swagger.v3.oas.annotations.Operation
import io.swagger.v3.oas.annotations.tags.Tag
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

@Tag(name = "공고")
@RestController
@RequestMapping("/v1/admin/activities/uploads")
class ActivityAssetController(
    private val files: ActivityAssetService,
) {
    @Operation(summary = "공고 첨부파일 미리보기 URL 발급")
    @PostMapping("/preview")
    fun preview(
        @Valid @RequestBody request: ActivityAssetCompletion,
    ): ResponseEntity<ResponseWrapper<ActivityAssetConfirmation>> =
        ResponseEntity
            .ok()
            .cacheControl(CacheControl.noStore())
            .body(ResponseWrapper.success(SuccessCode.GET_PRESIGNED_URL, files.preview(request.objectKey)))

    @Operation(summary = "공고 첨부파일 업로드 URL 발급")
    @PostMapping
    fun prepare(
        @AuthenticationPrincipal admin: AdminPrincipal,
        @Valid @RequestBody request: ActivityAssetUploadRequest,
    ): ResponseWrapper<ActivityAssetUpload> = ResponseWrapper.success(SuccessCode.GET_PRESIGNED_URL, files.prepare(admin.id, request))

    @Operation(summary = "공고 첨부파일 업로드 완료")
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
