package picklab.backend.admin.activity.application.query

import org.springframework.data.domain.PageRequest
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import picklab.backend.activity.domain.entity.CompetitionActivity
import picklab.backend.activity.domain.entity.EducationActivity
import picklab.backend.activity.domain.entity.ExternalActivity
import picklab.backend.activity.domain.entity.SeminarActivity
import picklab.backend.activity.domain.enums.ActivityType
import picklab.backend.activity.domain.enums.EducationFormatType
import picklab.backend.activity.domain.repository.ActivityJobCategoryRepository
import picklab.backend.activity.domain.service.ActivityService
import picklab.backend.activity.domain.service.ActivityUploadFileService
import picklab.backend.activity.entrypoint.request.ActivityJobCategoryRequest
import picklab.backend.activity.entrypoint.request.ActivityUploadFileRequest
import picklab.backend.common.model.PageResponse
import picklab.backend.common.model.toPageResponse
import java.time.LocalDate

@Service
class AdminActivityQueryService(
    private val queryRepository: AdminActivityQueryRepository,
    private val activityService: ActivityService,
    private val activityJobCategories: ActivityJobCategoryRepository,
    private val activityUploadFiles: ActivityUploadFileService,
) {
    @Transactional(readOnly = true)
    fun list(filter: AdminActivityFilter): PageResponse<AdminActivitySummary> =
        queryRepository
            .findActivities(filter, PageRequest.of(filter.page - 1, filter.size), LocalDate.now())
            .toPageResponse()

    @Transactional(readOnly = true)
    fun detail(id: Long): AdminActivityDetail {
        val target = activityService.mustFindById(id)
        val seminar = target as? SeminarActivity
        val education = target as? EducationActivity
        val competition = target as? CompetitionActivity
        return AdminActivityDetail(
            id = id,
            type = ActivityType.findByType(checkNotNull(target.activityType)),
            activityGroupId = target.activityGroup?.id,
            title = target.title,
            organizer = target.organizer,
            organizerType = target.organizerType,
            audiences = target.audiences(),
            locations = if (education?.format == EducationFormatType.ONLINE) emptyList() else target.locations(),
            domains = target.domains(),
            recruitmentStartDate = target.recruitmentStartDate,
            recruitmentEndDate = target.recruitmentEndDate,
            recruitmentEndType = target.recruitmentEndType,
            startDate = target.startDate,
            endDate = target.endDate,
            status = target.status,
            duration = target.duration.takeIf { it >= 0 },
            homepageUrl = target.activityHomepageUrl,
            applicationUrl = target.activityApplicationUrl,
            thumbnailUrl = target.activityThumbnailUrl,
            description = target.description,
            benefit = target.benefit,
            jobCategories =
                activityJobCategories.findByActivityId(id).map {
                    ActivityJobCategoryRequest(it.jobCategory.jobGroup, it.jobCategory.jobDetail)
                },
            uploadFiles = activityUploadFiles.findByActivityId(id).map { ActivityUploadFileRequest(it.name, it.url) },
            visible = target.visible,
            activityField = (target as? ExternalActivity)?.activityField,
            seminarStartsAt = seminar?.seminarStartsAt,
            seminarEndsAt = seminar?.seminarEndsAt,
            seminarVenue = seminar?.seminarVenue,
            educationFormat = education?.format,
            costType = education?.costType,
            cost = education?.cost ?: competition?.cost,
            firstPrize = competition?.firstPrize,
        )
    }
}
