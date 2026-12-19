package picklab.backend.admin.review.application.command

import jakarta.validation.constraints.Min
import jakarta.validation.constraints.Size
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import picklab.backend.common.model.BusinessException
import picklab.backend.common.model.ErrorCode
import picklab.backend.review.domain.enums.ReviewApprovalStatus
import picklab.backend.review.domain.enums.ReviewRejectionReason
import picklab.backend.review.domain.service.ReviewService

@Service
class AdminReviewCommandService(
    private val reviewService: ReviewService,
) {
    @Transactional
    fun decide(
        id: Long,
        decision: AdminReviewDecision,
    ) {
        val target = reviewService.mustFindForUpdate(id)
        if (target.objectKey.isNullOrBlank()) throw BusinessException(ErrorCode.REVIEW_NOT_FOUND)
        if (target.reviewApprovalStatus != ReviewApprovalStatus.PENDING || target.revision != decision.revision) {
            throw BusinessException(ErrorCode.REVIEW_ALREADY_CHANGED)
        }

        val detail = decision.detail?.trim()?.takeIf { it.isNotEmpty() }
        when (decision.status) {
            ReviewApprovalStatus.APPROVED -> {
                if (decision.reason != null || detail != null) throw BusinessException(ErrorCode.INVALID_INPUT_VALUE)
                target.recordDecision(ReviewApprovalStatus.APPROVED, null, null)
            }
            ReviewApprovalStatus.REJECTED -> {
                val reason = decision.reason ?: throw BusinessException(ErrorCode.INVALID_INPUT_VALUE)
                if (reason == ReviewRejectionReason.OTHER && detail == null) {
                    throw BusinessException(ErrorCode.INVALID_INPUT_VALUE)
                }
                target.recordDecision(ReviewApprovalStatus.REJECTED, reason, detail)
            }
            ReviewApprovalStatus.PENDING -> throw BusinessException(ErrorCode.INVALID_INPUT_VALUE)
        }
    }
}

data class AdminReviewDecision(
    val status: ReviewApprovalStatus,
    @field:Min(0)
    val revision: Long,
    val reason: ReviewRejectionReason? = null,
    @field:Size(max = 1000)
    val detail: String? = null,
)
