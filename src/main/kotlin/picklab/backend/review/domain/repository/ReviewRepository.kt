package picklab.backend.review.domain.repository

import jakarta.persistence.LockModeType
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Lock
import org.springframework.data.jpa.repository.Query
import picklab.backend.review.domain.entity.Review

interface ReviewRepository : JpaRepository<Review, Long> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT r FROM Review r WHERE r.id = :id")
    fun findForUpdate(id: Long): Review?

    fun existsByActivityIdAndMemberId(
        activityId: Long,
        memberId: Long,
    ): Boolean

    fun existsByActivityIdAndMemberIdAndDeletedAtIsNull(
        activityId: Long,
        memberId: Long,
    ): Boolean
}
