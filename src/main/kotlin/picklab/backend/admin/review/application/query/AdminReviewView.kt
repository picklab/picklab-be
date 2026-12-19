package picklab.backend.admin.review.application.query

import picklab.backend.activity.domain.enums.ActivityType
import picklab.backend.common.model.PageResponse
import picklab.backend.review.domain.enums.ReviewApprovalStatus
import picklab.backend.review.domain.enums.ReviewRejectionReason
import java.time.LocalDateTime

data class AdminReviewPage(
    val reviews: PageResponse<AdminReviewSummary>,
    val statusCounts: Map<ReviewApprovalStatus, Long>,
)

data class AdminReviewSummary(
    val id: Long,
    val activityType: ActivityType,
    val activityTitle: String,
    val author: String,
    val overallScore: Int,
    val summary: String,
    val createdAt: LocalDateTime,
    val status: ReviewApprovalStatus,
)

data class AdminReviewDetail(
    val review: AdminReviewSummary,
    val organization: String?,
    val infoScore: Int,
    val difficultyScore: Int,
    val benefitScore: Int,
    val strength: String,
    val weakness: String,
    val tips: String?,
    val jobRelevanceScore: Int,
    val revision: Long,
    val rejectionReason: ReviewRejectionReason?,
    val rejectionDetail: String?,
)

data class AdminReviewEvidence(
    val fileName: String,
    val contentType: String?,
    val size: Long,
    val url: String,
)
