package picklab.backend.review.application

import org.springframework.data.domain.Page
import org.springframework.data.domain.PageRequest
import org.springframework.data.domain.Sort
import org.springframework.stereotype.Component
import org.springframework.transaction.annotation.Transactional
import picklab.backend.activity.domain.service.ActivityService
import picklab.backend.common.model.BusinessException
import picklab.backend.common.model.ErrorCode
import picklab.backend.job.domain.service.JobService
import picklab.backend.member.domain.MemberService
import picklab.backend.participation.domain.service.ActivityParticipationService
import picklab.backend.review.application.mapper.toDetailView
import picklab.backend.review.application.mapper.toEntity
import picklab.backend.review.application.model.ActivityReviewListQueryRequest
import picklab.backend.review.application.model.ActivityReviewWithHelpful
import picklab.backend.review.application.model.MyReviewListQueryRequest
import picklab.backend.review.application.model.ReviewCreateCommand
import picklab.backend.review.application.model.ReviewUpdateCommand
import picklab.backend.review.application.query.model.MyReviewDetailView
import picklab.backend.review.application.query.model.MyReviewListView
import picklab.backend.review.application.service.ReviewEvidenceService
import picklab.backend.review.application.service.ReviewOverviewQueryService
import picklab.backend.review.domain.enums.ReviewRejectionReason
import picklab.backend.review.domain.policy.ReviewApprovalDecider
import picklab.backend.review.domain.service.ReviewHelpfulService
import picklab.backend.review.domain.service.ReviewService

@Component
class ReviewUseCase(
    private val reviewService: ReviewService,
    private val memberService: MemberService,
    private val activityService: ActivityService,
    private val activityParticipationService: ActivityParticipationService,
    private val reviewOverviewQueryService: ReviewOverviewQueryService,
    private val jobService: JobService,
    private val reviewHelpfulService: ReviewHelpfulService,
    private val reviewEvidenceService: ReviewEvidenceService,
) {
    @Transactional
    fun createReview(command: ReviewCreateCommand) {
        val member = memberService.findActiveMember(command.memberId)
        val activity = activityService.mustFindById(command.activityId)
        activityParticipationService.validateCanWriteReview(member.id, activity.id)
        if (reviewService.existsByActivityIdAndMemberId(activity.id, member.id)) {
            throw BusinessException(ErrorCode.ALREADY_EXISTS_REVIEW)
        }
        if (command.jobDetail != null && command.jobDetail.group != command.jobGroup) {
            throw BusinessException(ErrorCode.JOB_CATEGORY_MISMATCH_INPUT)
        }
        val jobCategory =
            jobService.getJobCategoryByGroupAndDetail(command.jobGroup, command.jobDetail)
                ?: throw BusinessException(ErrorCode.JOB_CATEGORY_NOT_FOUND)
        val objectKey = reviewEvidenceService.confirmUpload(command.objectKey, member.id, activity.id)
        val approvalStatus = ReviewApprovalDecider.decideOnCreate(objectKey)
        reviewService.save(command.toEntity(approvalStatus, objectKey, member, activity, jobCategory))
    }

    @Transactional(readOnly = true)
    fun getMyReview(
        id: Long,
        memberId: Long,
    ): MyReviewDetailView {
        val review = reviewService.mustFindById(id)
        val member = memberService.findActiveMember(memberId)
        if (member.id != review.member.id) {
            throw BusinessException(ErrorCode.CANNOT_READ_REVIEW)
        }
        return review.toDetailView()
    }

    fun getMyReviews(req: MyReviewListQueryRequest): Page<MyReviewListView> {
        val member = memberService.findActiveMember(req.memberId)
        val pageable =
            PageRequest.of(
                req.page - 1,
                req.size,
                Sort.by("createdAt").descending(),
            )

        return reviewOverviewQueryService.findMyReviews(member.id, pageable)
    }

    @Transactional(readOnly = true)
    fun getReviewsByActivity(
        request: ActivityReviewListQueryRequest,
        activityId: Long,
        memberId: Long?,
        page: Int,
        size: Int,
    ): Page<ActivityReviewWithHelpful> {
        memberId?.let { memberService.findActiveMember(it) }
        val activity = activityService.mustFindVisibleById(activityId)
        val pageable =
            PageRequest.of(
                page - 1,
                size,
                Sort.by("createdAt").descending(),
            )
        val reviews =
            reviewOverviewQueryService
                .findActivityReviews(request, activity.id, pageable)
        val reviewIds = reviews.content.map { it.id }
        val helpfulCounts = reviewHelpfulService.countByReviewIds(reviewIds)
        val helpfulReviewIds = reviewHelpfulService.findHelpfulReviewIds(memberId, reviewIds)

        return reviews.map { review ->
            ActivityReviewWithHelpful(
                review = review,
                helpfulCount = helpfulCounts[review.id] ?: 0L,
                isHelpful = review.id in helpfulReviewIds,
            )
        }
    }

    @Transactional
    fun markReviewHelpful(
        memberId: Long,
        reviewId: Long,
    ) {
        val member = memberService.findActiveMember(memberId)
        val review = reviewService.mustFindById(reviewId)
        reviewHelpfulService.markHelpful(member.id, review.id)
    }

    @Transactional
    fun unmarkReviewHelpful(
        memberId: Long,
        reviewId: Long,
    ) {
        val member = memberService.findActiveMember(memberId)
        val review = reviewService.mustFindById(reviewId)
        reviewHelpfulService.unmarkHelpful(member.id, review.id)
    }

    @Transactional
    fun updateReview(command: ReviewUpdateCommand) {
        val member = memberService.findActiveMember(command.memberId)
        val review = reviewService.mustFindForUpdate(command.id)
        if (member.id != review.member.id) {
            throw BusinessException(ErrorCode.CANNOT_UPDATE_REVIEW)
        }
        if (command.jobDetail != null && command.jobDetail.group != command.jobGroup) {
            throw BusinessException(ErrorCode.JOB_CATEGORY_MISMATCH_INPUT)
        }
        val jobCategory =
            jobService.getJobCategoryByGroupAndDetail(command.jobGroup, command.jobDetail)
                ?: throw BusinessException(ErrorCode.JOB_CATEGORY_NOT_FOUND)
        val objectKey =
            reviewEvidenceService.confirmUpdate(
                command.objectKey,
                review.objectKey,
                member.id,
                review.referencedActivityId(),
            )
        val resubmitsContent =
            review.rejectionReason == ReviewRejectionReason.INAPPROPRIATE_CONTENT &&
                (
                    review.summary != command.summary ||
                        review.strength != command.strength ||
                        review.weakness != command.weakness ||
                        review.tips != command.tips
                )
        val updatedApprovalStatus =
            ReviewApprovalDecider.decideOnUpdate(
                review.objectKey,
                objectKey,
                review.reviewApprovalStatus,
                resubmitsContent,
            )

        review.update(
            overallScore = command.overallScore,
            infoScore = command.infoScore,
            difficultyScore = command.difficultyScore,
            benefitScore = command.benefitScore,
            summary = command.summary,
            strength = command.strength,
            weakness = command.weakness,
            tips = command.tips,
            jobRelevanceScore = command.jobRelevanceScore,
            objectKey = objectKey,
            approvalStatus = updatedApprovalStatus,
            jobCategory = jobCategory,
        )
    }

    @Transactional
    fun deleteReview(
        memberId: Long,
        id: Long,
    ) {
        val review = reviewService.mustFindById(id)
        val member = memberService.findActiveMember(memberId)
        if (member.id != review.member.id) {
            throw BusinessException(ErrorCode.CANNOT_DELETE_REVIEW)
        }
        review.delete()
    }
}
