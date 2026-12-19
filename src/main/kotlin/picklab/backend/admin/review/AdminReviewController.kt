package picklab.backend.admin.review

import io.swagger.v3.oas.annotations.Operation
import io.swagger.v3.oas.annotations.tags.Tag
import jakarta.validation.Valid
import org.springdoc.core.annotations.ParameterObject
import org.springframework.http.CacheControl
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PatchMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController
import picklab.backend.admin.review.application.command.AdminReviewCommandService
import picklab.backend.admin.review.application.command.AdminReviewDecision
import picklab.backend.admin.review.application.query.AdminReviewDetail
import picklab.backend.admin.review.application.query.AdminReviewEvidence
import picklab.backend.admin.review.application.query.AdminReviewFilter
import picklab.backend.admin.review.application.query.AdminReviewPage
import picklab.backend.admin.review.application.query.AdminReviewQueryService
import picklab.backend.common.model.ResponseWrapper
import picklab.backend.common.model.SuccessCode

@Tag(name = "리뷰")
@RestController
@RequestMapping("/v1/admin/reviews")
class AdminReviewController(
    private val queryService: AdminReviewQueryService,
    private val commandService: AdminReviewCommandService,
) {
    @Operation(summary = "리뷰 심사 목록 조회")
    @GetMapping
    fun list(
        @Valid @ParameterObject filter: AdminReviewFilter,
    ): ResponseWrapper<AdminReviewPage> = ResponseWrapper.success(SuccessCode.GET_REVIEWS, queryService.list(filter))

    @Operation(summary = "리뷰 심사 상세 조회")
    @GetMapping("/{id}")
    fun detail(
        @PathVariable id: Long,
    ): ResponseWrapper<AdminReviewDetail> = ResponseWrapper.success(SuccessCode.GET_REVIEW, queryService.detail(id))

    @Operation(summary = "리뷰 증빙자료 다운로드 URL 발급")
    @GetMapping("/{id}/evidence")
    fun evidence(
        @PathVariable id: Long,
    ): ResponseEntity<ResponseWrapper<AdminReviewEvidence>> =
        ResponseEntity
            .ok()
            .cacheControl(CacheControl.noStore())
            .body(ResponseWrapper.success(SuccessCode.GET_PRESIGNED_URL, queryService.evidence(id)))

    @Operation(summary = "리뷰 승인·반려")
    @PatchMapping("/{id}/decision")
    fun decide(
        @PathVariable id: Long,
        @Valid @RequestBody decision: AdminReviewDecision,
    ): ResponseWrapper<Unit> {
        commandService.decide(id, decision)
        return ResponseWrapper.success(SuccessCode.REVIEW_DECISION_SAVED)
    }
}
