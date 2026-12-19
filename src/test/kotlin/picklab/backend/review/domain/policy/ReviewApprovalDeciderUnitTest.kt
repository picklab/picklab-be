package picklab.backend.review.domain.policy

import org.junit.jupiter.api.DisplayName
import picklab.backend.review.domain.enums.ReviewApprovalStatus
import kotlin.test.Test
import kotlin.test.assertEquals

class ReviewApprovalDeciderUnitTest {
    @Test
    fun `본문 사유로 반려된 리뷰는 같은 증빙으로 본문을 수정하면 다시 검토한다`() {
        val evidence = "review/1/10/abcd1234_20261002_120000.jpg"
        val result = ReviewApprovalDecider.decideOnUpdate(evidence, evidence, ReviewApprovalStatus.REJECTED, true)

        assertEquals(ReviewApprovalStatus.PENDING, result)
    }

    @Test
    @DisplayName("인증 자료 키가 없으면 승인 상태는 미승인(REJECTED)이어야 한다")
    fun objectKeyIsNullOrBlankReturnsRejected() {
        // given
        val originalObjectKey = "review/1/10/abcd1234_20261002_120000.jpg"
        val originalStatus = ReviewApprovalStatus.APPROVED

        // when
        listOf(null, "", " ").forEach { newObjectKey ->
            val result =
                ReviewApprovalDecider.decideOnUpdate(
                    originalObjectKey,
                    newObjectKey,
                    originalStatus,
                )

            // then
            assertEquals(ReviewApprovalStatus.REJECTED, result)
        }
    }

    @Test
    @DisplayName("인증 자료 키가 변경되지 않으면 기존 승인 상태를 유지한다")
    fun objectKeyUnchangedReturnsOriginalStatus() {
        // given
        val originalObjectKey = "review/1/10/abcd1234_20261002_120000.jpg"

        // when
        ReviewApprovalStatus.entries.forEach { originalStatus ->
            val result =
                ReviewApprovalDecider.decideOnUpdate(
                    originalObjectKey,
                    originalObjectKey,
                    originalStatus,
                )

            // then
            assertEquals(originalStatus, result)
        }
    }

    @Test
    @DisplayName("인증 자료 키가 변경되면 상태는 승인 중(PENDING)이어야 한다")
    fun objectKeyChangedReturnsPending() {
        // given
        val originalObjectKey = "review/1/10/abcd1234_20261002_120000.jpg"
        val newObjectKey = "review/1/10/ffff1234_20261024_120000.jpg"
        val originalStatus = ReviewApprovalStatus.APPROVED

        // when
        val result =
            ReviewApprovalDecider.decideOnUpdate(
                originalObjectKey,
                newObjectKey,
                originalStatus,
            )

        // then
        assertEquals(ReviewApprovalStatus.PENDING, result)
    }
}
