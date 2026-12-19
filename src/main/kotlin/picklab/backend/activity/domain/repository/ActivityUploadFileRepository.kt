package picklab.backend.activity.domain.repository

import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Modifying
import org.springframework.data.jpa.repository.Query
import picklab.backend.activity.domain.entity.ActivityUploadFile

interface ActivityUploadFileRepository : JpaRepository<ActivityUploadFile, Long> {
    fun findByActivityIdOrderById(activityId: Long): List<ActivityUploadFile>

    @Query("SELECT COUNT(f) > 0 FROM ActivityUploadFile f JOIN f.activity a WHERE f.url = :url AND a.visible = true")
    fun existsVisibleFile(url: String): Boolean

    @Modifying
    @Query("DELETE FROM ActivityUploadFile file WHERE file.activity.id = :activityId")
    fun deleteAllByActivityId(activityId: Long)
}
