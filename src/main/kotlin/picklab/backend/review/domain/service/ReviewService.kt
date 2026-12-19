package picklab.backend.review.domain.service

import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import picklab.backend.common.model.BusinessException
import picklab.backend.common.model.ErrorCode
import picklab.backend.review.domain.entity.Review
import picklab.backend.review.domain.repository.ReviewRepository

@Service
class ReviewService(
    private val reviewRepository: ReviewRepository,
) {
    fun mustFindForUpdate(id: Long): Review = reviewRepository.findForUpdate(id) ?: throw BusinessException(ErrorCode.REVIEW_NOT_FOUND)

    @Transactional
    fun save(entity: Review): Review = reviewRepository.save(entity)

    fun existsByActivityIdAndMemberId(
        activityId: Long,
        memberId: Long,
    ): Boolean = reviewRepository.existsByActivityIdAndMemberId(activityId, memberId)

    fun existsActiveByActivityIdAndMemberId(
        activityId: Long,
        memberId: Long,
    ): Boolean = reviewRepository.existsByActivityIdAndMemberIdAndDeletedAtIsNull(activityId, memberId)

    fun mustFindById(id: Long): Review =
        reviewRepository
            .findById(id)
            .orElseThrow { throw BusinessException(ErrorCode.REVIEW_NOT_FOUND) }
}
