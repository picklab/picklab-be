package picklab.backend.activity.application

import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import picklab.backend.activity.application.mapper.toEntities
import picklab.backend.activity.application.mapper.toEntity
import picklab.backend.activity.application.mapper.toUploadFileEntities
import picklab.backend.activity.application.model.ActivityCreateCommand
import picklab.backend.activity.domain.entity.Activity
import picklab.backend.activity.domain.repository.ActivityJobCategoryRepository
import picklab.backend.activity.domain.repository.ActivityUploadFileRepository
import picklab.backend.activity.domain.service.ActivityJobCategoryService
import picklab.backend.activity.domain.service.ActivityService
import picklab.backend.activity.domain.service.ActivityUploadFileService
import picklab.backend.activitygroup.domain.service.ActivityGroupService
import picklab.backend.common.model.BusinessException
import picklab.backend.common.model.ErrorCode
import picklab.backend.job.domain.service.JobService

@Service
class ActivityRegistrationService(
    private val activityService: ActivityService,
    private val activityGroupService: ActivityGroupService,
    private val activityJobCategoryService: ActivityJobCategoryService,
    private val activityUploadFileService: ActivityUploadFileService,
    private val activityJobCategoryRepository: ActivityJobCategoryRepository,
    private val activityUploadFileRepository: ActivityUploadFileRepository,
    private val jobService: JobService,
) {
    fun prepare(command: ActivityCreateCommand): Activity {
        val group = command.activityGroupId?.let(activityGroupService::mustFindById)
        return command.toEntity(group)
    }

    @Transactional
    fun register(
        command: ActivityCreateCommand,
        activity: Activity = prepare(command),
    ): Long {
        val saved = activityService.save(activity)
        saveReferences(saved, command)
        return saved.id
    }

    @Transactional
    fun replaceReferences(
        activity: Activity,
        command: ActivityCreateCommand,
    ) {
        activityJobCategoryRepository.deleteAllByActivityId(activity.id)
        activityUploadFileRepository.deleteAllByActivityId(activity.id)
        saveReferences(activity, command)
    }

    private fun saveReferences(
        activity: Activity,
        command: ActivityCreateCommand,
    ) {
        val jobCategories =
            command.jobCategories.distinct().map { jobCategory ->
                if (jobCategory.jobDetail != null && jobCategory.jobDetail.group != jobCategory.jobGroup) {
                    throw BusinessException(ErrorCode.JOB_CATEGORY_MISMATCH_INPUT)
                }
                jobService.getJobCategoryByGroupAndDetail(jobCategory.jobGroup, jobCategory.jobDetail)
                    ?: throw BusinessException(ErrorCode.JOB_CATEGORY_NOT_FOUND)
            }

        activityJobCategoryService.saveAll(jobCategories.toEntities(activity))
        activityUploadFileService.saveAll(command.toUploadFileEntities(activity))
    }
}
