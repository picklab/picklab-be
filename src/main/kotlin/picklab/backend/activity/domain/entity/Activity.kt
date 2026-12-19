package picklab.backend.activity.domain.entity

import jakarta.persistence.CollectionTable
import jakarta.persistence.Column
import jakarta.persistence.DiscriminatorColumn
import jakarta.persistence.DiscriminatorType
import jakarta.persistence.ElementCollection
import jakarta.persistence.Entity
import jakarta.persistence.EnumType
import jakarta.persistence.Enumerated
import jakarta.persistence.FetchType
import jakarta.persistence.Inheritance
import jakarta.persistence.InheritanceType
import jakarta.persistence.JoinColumn
import jakarta.persistence.ManyToOne
import jakarta.persistence.Table
import org.hibernate.annotations.Comment
import org.hibernate.annotations.SQLDelete
import org.hibernate.annotations.SQLRestriction
import picklab.backend.activity.domain.enums.DomainType
import picklab.backend.activity.domain.enums.LocationType
import picklab.backend.activity.domain.enums.OrganizerType
import picklab.backend.activity.domain.enums.ParticipantType
import picklab.backend.activity.domain.enums.RecruitmentEndType
import picklab.backend.activity.domain.enums.RecruitmentStatus
import picklab.backend.activitygroup.domain.entity.ActivityGroup
import picklab.backend.common.model.SoftDeleteEntity
import java.time.LocalDate

@Entity
@Inheritance(strategy = InheritanceType.SINGLE_TABLE)
@DiscriminatorColumn(
    name = "activity_type",
    discriminatorType = DiscriminatorType.STRING,
)
@Table(name = "activity")
@SQLDelete(sql = "UPDATE activity SET deleted_at = NOW() WHERE id = ?")
@SQLRestriction("deleted_at IS NULL")
abstract class Activity(
    @Column(name = "activity_type", insertable = false, updatable = false)
    @Comment("활동 유형 (대외활동, 공모전/해커톤, 강연/세미나, 교육)")
    val activityType: String? = null,
    @Column(name = "title", nullable = false, length = 50)
    @Comment("활동명")
    var title: String,
    @Column(name = "organizer")
    @Comment("주최 기관/단체명")
    var organizer: String? = null,
    @Column(name = "organizer_type", nullable = false, length = 50)
    @Enumerated(EnumType.STRING)
    @Comment("주최 기관 유형")
    var organizerType: OrganizerType,
    @Column(name = "target_audience", nullable = false, length = 50)
    @Enumerated(EnumType.STRING)
    @Comment("참여대상")
    var targetAudience: ParticipantType,
    @Column(name = "recruitment_start_date", nullable = false)
    @Comment("모집 시작일")
    var recruitmentStartDate: LocalDate,
    @Column(name = "recruitment_end_date")
    @Comment("모집 종료일")
    var recruitmentEndDate: LocalDate?,
    @Column(name = "recruitment_end_type", nullable = false, length = 50)
    @Enumerated(EnumType.STRING)
    @Comment("모집 종료 유형")
    var recruitmentEndType: RecruitmentEndType = RecruitmentEndType.FIXED,
    @Column(name = "start_date", nullable = false)
    @Comment("활동 시작일")
    var startDate: LocalDate,
    @Column(name = "end_date")
    @Comment("활동 종료일")
    var endDate: LocalDate?,
    @Column(name = "status", nullable = false)
    @Enumerated(EnumType.STRING)
    @Comment("모집 상태(모집 중, 모집 마감)")
    var status: RecruitmentStatus,
    @Column(name = "view_count", nullable = false)
    @Comment("조회수")
    var viewCount: Long = 0L,
    @Column(name = "duration", nullable = false)
    @Comment("활동 기간(일)")
    var duration: Int = UNLIMITED_DURATION,
    @Column(name = "activity_homepage_url")
    @Comment("활동 홈페이지 URL")
    var activityHomepageUrl: String? = null,
    @Column(name = "activity_application_url")
    @Comment("활동 신청 URL")
    var activityApplicationUrl: String? = null,
    @Column(name = "activity_thumbnail_url")
    @Comment("활동 썸네일 이미지 URL")
    var activityThumbnailUrl: String? = null,
    @Column(name = "description", length = 2000)
    @Comment("활동 내용")
    var description: String? = null,
    @Column(name = "benefit", length = 2000)
    @Comment("활동 혜택")
    var benefit: String = "",
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "group_id")
    var activityGroup: ActivityGroup?,
) : SoftDeleteEntity() {
    @Column(nullable = false)
    var visible: Boolean = true

    @ElementCollection
    @CollectionTable(name = "activity_additional_audience", joinColumns = [JoinColumn(name = "activity_id")])
    @Column(name = "audience", nullable = false, length = 50)
    @Enumerated(EnumType.STRING)
    var additionalAudiences: MutableSet<ParticipantType> = mutableSetOf()

    @ElementCollection
    @CollectionTable(name = "activity_additional_location", joinColumns = [JoinColumn(name = "activity_id")])
    @Column(name = "location", nullable = false, length = 50)
    @Enumerated(EnumType.STRING)
    var additionalLocations: MutableSet<LocationType> = mutableSetOf()

    @ElementCollection
    @CollectionTable(name = "activity_additional_domain", joinColumns = [JoinColumn(name = "activity_id")])
    @Column(name = "domain", nullable = false, length = 50)
    @Enumerated(EnumType.STRING)
    var additionalDomains: MutableSet<DomainType> = mutableSetOf()

    fun audiences(): List<ParticipantType> = (listOf(targetAudience) + additionalAudiences.sorted()).distinct()

    fun locations(): List<LocationType> {
        val primary =
            when (this) {
                is EducationActivity -> location
                is ExternalActivity -> location
                is SeminarActivity -> location
                else -> null
            }
        return (listOfNotNull(primary) + additionalLocations.sorted()).distinct()
    }

    fun domains(): List<DomainType> =
        if (this is CompetitionActivity) (listOf(domain) + additionalDomains.sorted()).distinct() else emptyList()

    init {
        require(recruitmentEndType != RecruitmentEndType.FIXED || recruitmentEndDate != null) {
            "날짜 지정 유형은 모집 종료일이 필수입니다."
        }
    }

    companion object {
        const val UNLIMITED_DURATION = -1
    }

    fun increaseViewCount() {
        this.viewCount++
    }

    fun isRecruiting(today: LocalDate): Boolean =
        when (recruitmentEndType) {
            RecruitmentEndType.FIXED -> !today.isAfter(recruitmentEndDate!!)
            RecruitmentEndType.ALWAYS_OPEN -> true
            RecruitmentEndType.CLOSE_ON_HIRE -> status == RecruitmentStatus.OPEN
        }
}
