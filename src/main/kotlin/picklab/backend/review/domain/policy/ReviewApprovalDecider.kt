package picklab.backend.review.domain.policy

import picklab.backend.review.domain.enums.ReviewApprovalStatus

object ReviewApprovalDecider {
    fun decideOnCreate(objectKey: String?): ReviewApprovalStatus =
        if (objectKey.isNullOrBlank()) ReviewApprovalStatus.REJECTED else ReviewApprovalStatus.PENDING

    fun decideOnUpdate(
        originalObjectKey: String?,
        newObjectKey: String?,
        originalStatus: ReviewApprovalStatus,
        resubmitRejectedContent: Boolean = false,
    ): ReviewApprovalStatus =
        when {
            newObjectKey.isNullOrBlank() -> ReviewApprovalStatus.REJECTED
            newObjectKey != originalObjectKey -> ReviewApprovalStatus.PENDING
            originalStatus == ReviewApprovalStatus.REJECTED && resubmitRejectedContent -> ReviewApprovalStatus.PENDING
            else -> originalStatus
        }
}
