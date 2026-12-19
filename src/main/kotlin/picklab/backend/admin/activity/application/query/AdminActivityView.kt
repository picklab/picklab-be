package picklab.backend.admin.activity.application.query

import picklab.backend.activity.domain.enums.ActivityFieldType
import picklab.backend.activity.domain.enums.ActivityType
import picklab.backend.activity.domain.enums.DomainType
import picklab.backend.activity.domain.enums.EducationCostType
import picklab.backend.activity.domain.enums.EducationFormatType
import picklab.backend.activity.domain.enums.LocationType
import picklab.backend.activity.domain.enums.OrganizerType
import picklab.backend.activity.domain.enums.ParticipantType
import picklab.backend.activity.domain.enums.RecruitmentEndType
import picklab.backend.activity.domain.enums.RecruitmentStatus
import picklab.backend.activity.entrypoint.request.ActivityJobCategoryRequest
import picklab.backend.activity.entrypoint.request.ActivityUploadFileRequest
import java.time.LocalDate
import java.time.LocalDateTime

data class AdminActivitySummary(
    val id: Long,
    val type: ActivityType,
    val title: String,
    val organizer: String?,
    val recruitmentStartDate: LocalDate,
    val recruitmentEndDate: LocalDate?,
    val status: AdminRecruitmentStatus,
    val viewCount: Long,
    val createdAt: LocalDateTime,
    val visible: Boolean,
)

data class AdminActivityDetail(
    val id: Long,
    val type: ActivityType,
    val activityGroupId: Long?,
    val title: String,
    val organizer: String?,
    val organizerType: OrganizerType,
    val audiences: List<ParticipantType>,
    val locations: List<LocationType>,
    val domains: List<DomainType>,
    val recruitmentStartDate: LocalDate,
    val recruitmentEndDate: LocalDate?,
    val recruitmentEndType: RecruitmentEndType,
    val startDate: LocalDate,
    val endDate: LocalDate?,
    val status: RecruitmentStatus,
    val duration: Int?,
    val homepageUrl: String?,
    val applicationUrl: String?,
    val thumbnailUrl: String?,
    val description: String?,
    val benefit: String,
    val jobCategories: List<ActivityJobCategoryRequest>,
    val uploadFiles: List<ActivityUploadFileRequest>,
    val visible: Boolean,
    val activityField: ActivityFieldType?,
    val seminarStartsAt: LocalDateTime?,
    val seminarEndsAt: LocalDateTime?,
    val seminarVenue: String?,
    val educationFormat: EducationFormatType?,
    val costType: EducationCostType?,
    val cost: Long?,
    val firstPrize: Long?,
)
