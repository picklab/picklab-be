package picklab.backend.activity.domain.repository

import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Modifying
import org.springframework.data.jpa.repository.Query
import picklab.backend.activity.domain.entity.ActivityJobCategory

interface ActivityJobCategoryRepository : JpaRepository<ActivityJobCategory, Long> {
    @Query("SELECT relation FROM ActivityJobCategory relation JOIN FETCH relation.jobCategory WHERE relation.activity.id = :activityId")
    fun findByActivityId(activityId: Long): List<ActivityJobCategory>

    @Modifying
    @Query("DELETE FROM ActivityJobCategory relation WHERE relation.activity.id = :activityId")
    fun deleteAllByActivityId(activityId: Long)
}
