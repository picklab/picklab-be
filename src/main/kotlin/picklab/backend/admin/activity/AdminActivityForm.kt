package picklab.backend.admin.activity

import jakarta.validation.Valid
import jakarta.validation.constraints.Min
import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.NotEmpty
import jakarta.validation.constraints.Size
import picklab.backend.activity.application.mapper.isActivityAssetKey
import picklab.backend.activity.application.model.ActivityCreateCommand
import picklab.backend.activity.application.model.CompetitionActivityCreateCommand
import picklab.backend.activity.application.model.EducationActivityCreateCommand
import picklab.backend.activity.application.model.ExternalActivityCreateCommand
import picklab.backend.activity.application.model.SeminarActivityCreateCommand
import picklab.backend.activity.domain.entity.Activity
import picklab.backend.activity.domain.entity.CompetitionActivity
import picklab.backend.activity.domain.entity.SeminarActivity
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
import picklab.backend.common.model.BusinessException
import picklab.backend.common.model.ErrorCode
import java.net.URI
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.temporal.ChronoUnit

data class AdminActivityForm(
    val type: ActivityType,
    @field:Min(1)
    val activityGroupId: Long? = null,
    @field:NotBlank
    @field:Size(max = 50)
    val title: String,
    @field:Size(max = 100)
    val organizer: String?,
    val organizerType: OrganizerType,
    @field:NotEmpty
    val audiences: List<ParticipantType>,
    val locations: List<LocationType> = emptyList(),
    val domains: List<DomainType> = emptyList(),
    val recruitmentStartDate: LocalDate,
    val recruitmentEndDate: LocalDate? = null,
    val recruitmentEndType: RecruitmentEndType = RecruitmentEndType.FIXED,
    val startDate: LocalDate,
    val endDate: LocalDate? = null,
    val status: RecruitmentStatus = RecruitmentStatus.OPEN,
    @field:Min(0)
    val duration: Int? = null,
    @field:Size(max = 255)
    val homepageUrl: String? = null,
    @field:Size(max = 255)
    val applicationUrl: String? = null,
    @field:Size(max = 255)
    val thumbnailUrl: String? = null,
    @field:Size(max = 2000)
    val description: String? = null,
    @field:Size(max = 2000)
    val benefit: String = "",
    @field:Valid
    val jobCategories: List<ActivityJobCategoryRequest> = emptyList(),
    @field:Valid
    val uploadFiles: List<ActivityUploadFileRequest> = emptyList(),
    val visible: Boolean? = null,
    val activityField: ActivityFieldType? = null,
    val seminarStartsAt: LocalDateTime? = null,
    val seminarEndsAt: LocalDateTime? = null,
    @field:Size(max = 255)
    val seminarVenue: String? = null,
    val educationFormat: EducationFormatType? = null,
    val costType: EducationCostType? = null,
    @field:Min(0)
    val cost: Long? = null,
    @field:Min(0)
    val firstPrize: Long? = null,
) {
    fun toCommand(today: LocalDate): ActivityCreateCommand {
        validate()
        val days = duration ?: endDate?.let { ChronoUnit.DAYS.between(startDate, it).toInt() } ?: Activity.UNLIMITED_DURATION
        val jobCommands = jobCategories.map { it.toCommand() }
        val fileCommands = uploadFiles.map { it.toCommand() }
        val recruitmentStatus =
            when (recruitmentEndType) {
                RecruitmentEndType.FIXED -> if (recruitmentEndDate!!.isBefore(today)) RecruitmentStatus.CLOSED else RecruitmentStatus.OPEN
                RecruitmentEndType.ALWAYS_OPEN -> RecruitmentStatus.OPEN
                RecruitmentEndType.CLOSE_ON_HIRE -> status
            }

        return when (type) {
            ActivityType.EXTRACURRICULAR ->
                ExternalActivityCreateCommand(
                    activityGroupId = activityGroupId,
                    title = title,
                    organizer = organizer,
                    organizerType = organizerType,
                    targetAudience = audiences.first(),
                    recruitmentStartDate = recruitmentStartDate,
                    recruitmentEndDate = recruitmentEndDate,
                    recruitmentEndType = recruitmentEndType,
                    startDate = startDate,
                    endDate = endDate,
                    status = recruitmentStatus,
                    duration = days,
                    activityHomepageUrl = homepageUrl,
                    activityApplicationUrl = applicationUrl,
                    activityThumbnailUrl = thumbnailUrl,
                    description = description,
                    benefit = benefit,
                    jobCategories = jobCommands,
                    uploadFiles = fileCommands,
                    location = locations.first(),
                    activityField = activityField.required(),
                )

            ActivityType.SEMINAR ->
                SeminarActivityCreateCommand(
                    activityGroupId = activityGroupId,
                    title = title,
                    organizer = organizer,
                    organizerType = organizerType,
                    targetAudience = audiences.first(),
                    recruitmentStartDate = recruitmentStartDate,
                    recruitmentEndDate = recruitmentEndDate,
                    recruitmentEndType = recruitmentEndType,
                    startDate = startDate,
                    endDate = endDate,
                    status = recruitmentStatus,
                    duration = days,
                    activityHomepageUrl = homepageUrl,
                    activityApplicationUrl = applicationUrl,
                    activityThumbnailUrl = thumbnailUrl,
                    description = description,
                    benefit = benefit,
                    jobCategories = jobCommands,
                    uploadFiles = fileCommands,
                    location = locations.first(),
                )

            ActivityType.EDUCATION ->
                EducationActivityCreateCommand(
                    activityGroupId = activityGroupId,
                    title = title,
                    organizer = organizer,
                    organizerType = organizerType,
                    targetAudience = audiences.first(),
                    recruitmentStartDate = recruitmentStartDate,
                    recruitmentEndDate = recruitmentEndDate,
                    recruitmentEndType = recruitmentEndType,
                    startDate = startDate,
                    endDate = endDate,
                    status = recruitmentStatus,
                    duration = days,
                    activityHomepageUrl = homepageUrl,
                    activityApplicationUrl = applicationUrl,
                    activityThumbnailUrl = thumbnailUrl,
                    description = description,
                    benefit = benefit,
                    jobCategories = jobCommands,
                    uploadFiles = fileCommands,
                    location = locations.firstOrNull(),
                    cost = cost ?: 0,
                    costType = costType.required(),
                    educationFormat = educationFormat.required(),
                )

            ActivityType.COMPETITION ->
                CompetitionActivityCreateCommand(
                    activityGroupId = activityGroupId,
                    title = title,
                    organizer = organizer,
                    organizerType = organizerType,
                    targetAudience = audiences.first(),
                    recruitmentStartDate = recruitmentStartDate,
                    recruitmentEndDate = recruitmentEndDate,
                    recruitmentEndType = recruitmentEndType,
                    startDate = startDate,
                    endDate = endDate,
                    status = recruitmentStatus,
                    duration = days,
                    activityHomepageUrl = homepageUrl,
                    activityApplicationUrl = applicationUrl,
                    activityThumbnailUrl = thumbnailUrl,
                    description = description,
                    benefit = benefit,
                    jobCategories = jobCommands,
                    uploadFiles = fileCommands,
                    domain = domains.first(),
                    cost = cost.required(),
                )
        }
    }

    fun applySelections(activity: Activity) {
        activity.additionalAudiences = audiences.distinct().drop(1).toMutableSet()
        activity.additionalLocations = locations.distinct().drop(1).toMutableSet()
        activity.additionalDomains = domains.distinct().drop(1).toMutableSet()
        visible?.let { activity.visible = it }

        if (activity is SeminarActivity) {
            activity.seminarStartsAt = seminarStartsAt
            activity.seminarEndsAt = seminarEndsAt
            activity.seminarVenue = seminarVenue
        }
        if (activity is CompetitionActivity) activity.firstPrize = firstPrize
    }

    private fun validate() {
        if (audiences.isEmpty() ||
            !isWebUrl(applicationUrl) ||
            (recruitmentEndType == RecruitmentEndType.FIXED && recruitmentEndDate == null) ||
            (recruitmentEndDate != null && recruitmentEndDate < recruitmentStartDate) ||
            (endDate != null && endDate < startDate) ||
            (seminarEndsAt != null && (seminarStartsAt == null || seminarEndsAt < seminarStartsAt))
        ) {
            throw BusinessException(ErrorCode.INVALID_INPUT_VALUE)
        }

        val requiresLocation =
            type != ActivityType.COMPETITION &&
                !(type == ActivityType.EDUCATION && educationFormat == EducationFormatType.ONLINE)
        if (requiresLocation != locations.isNotEmpty() ||
            (type == ActivityType.COMPETITION) != domains.isNotEmpty()
        ) {
            throw BusinessException(ErrorCode.INVALID_INPUT_VALUE)
        }

        if (type == ActivityType.EDUCATION &&
            costType in setOf(EducationCostType.PAID, EducationCostType.PARTIALLY_GOVERNMENT) &&
            cost == null
        ) {
            throw BusinessException(ErrorCode.INVALID_INPUT_VALUE)
        }

        if (homepageUrl != null && !isWebUrl(homepageUrl)) throw BusinessException(ErrorCode.INVALID_INPUT_VALUE)
        if (!(listOfNotNull(thumbnailUrl) + uploadFiles.map { it.url }).all { isWebUrl(it) || isActivityAssetKey(it) }) {
            throw BusinessException(ErrorCode.INVALID_INPUT_VALUE)
        }
    }

    private fun isWebUrl(value: String?): Boolean {
        if (value == null) return false
        val uri = runCatching { URI(value) }.getOrNull() ?: return false
        return uri.host != null && uri.userInfo == null && uri.scheme?.lowercase() in setOf("http", "https")
    }

    private fun <T : Any> T?.required(): T = this ?: throw BusinessException(ErrorCode.INVALID_INPUT_VALUE)
}
