package picklab.backend.activity.domain.entity

import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.EnumType
import jakarta.persistence.Enumerated
import jakarta.persistence.Id
import jakarta.persistence.Table
import org.hibernate.annotations.Immutable
import picklab.backend.activity.domain.enums.OrganizerType
import java.time.LocalDate
import java.time.LocalDateTime

/** 활동 원본이 삭제되어도 소유자의 기존 기록을 표시하기 위한 읽기 전용 공고 정보. */
@Entity
@Immutable
@Table(name = "activity")
class RecordedActivity(
    @Id
    val id: Long,
    @Column(name = "title", nullable = false, length = 50)
    val title: String,
    @Column(name = "organizer")
    val organizer: String?,
    @Enumerated(EnumType.STRING)
    @Column(name = "organizer_type", nullable = false, length = 50)
    val organizerType: OrganizerType,
    @Column(name = "activity_type", nullable = false)
    val activityType: String,
    @Column(name = "activity_thumbnail_url")
    val activityThumbnailUrl: String?,
    @Column(name = "recruitment_start_date", nullable = false)
    val recruitmentStartDate: LocalDate,
    @Column(name = "recruitment_end_date")
    val recruitmentEndDate: LocalDate?,
    @Column(name = "start_date", nullable = false)
    val startDate: LocalDate,
    @Column(name = "end_date")
    val endDate: LocalDate?,
    @Column(name = "visible", nullable = false)
    val visible: Boolean,
    @Column(name = "deleted_at")
    val deletedAt: LocalDateTime?,
) {
    fun publicThumbnailUrl(): String? = activityThumbnailUrl.takeIf { visible && deletedAt == null }
}
