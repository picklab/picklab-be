package picklab.backend.admin.review.application.query

import org.springframework.data.domain.PageRequest
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import picklab.backend.common.model.BusinessException
import picklab.backend.common.model.ErrorCode
import picklab.backend.file.application.FileStoragePort

@Service
class AdminReviewQueryService(
    private val queryRepository: AdminReviewQueryRepository,
    private val fileStoragePort: FileStoragePort,
) {
    @Transactional(readOnly = true)
    fun list(filter: AdminReviewFilter): AdminReviewPage = queryRepository.findReviews(filter, PageRequest.of(filter.page - 1, filter.size))

    @Transactional(readOnly = true)
    fun detail(id: Long): AdminReviewDetail = queryRepository.findDetail(id) ?: throw BusinessException(ErrorCode.REVIEW_NOT_FOUND)

    @Transactional(readOnly = true)
    fun evidence(id: Long): AdminReviewEvidence {
        val key = queryRepository.findEvidenceKey(id) ?: throw BusinessException(ErrorCode.REVIEW_NOT_FOUND)
        val file = fileStoragePort.getDownload(key)
        return AdminReviewEvidence(key.substringAfterLast('/'), file.contentType, file.size, file.url)
    }
}
