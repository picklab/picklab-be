package picklab.backend.admin.review.application.query

import org.springframework.data.domain.Pageable

interface AdminReviewQueryRepository {
    fun findReviews(
        filter: AdminReviewFilter,
        pageable: Pageable,
    ): AdminReviewPage

    fun findDetail(id: Long): AdminReviewDetail?

    fun findEvidenceKey(id: Long): String?
}
