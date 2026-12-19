package picklab.backend.admin.activity

import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import picklab.backend.activity.application.ActivityRegistrationService
import picklab.backend.activity.domain.entity.Activity
import picklab.backend.activity.domain.entity.CompetitionActivity
import picklab.backend.activity.domain.entity.EducationActivity
import picklab.backend.activity.domain.entity.ExternalActivity
import picklab.backend.activity.domain.entity.SeminarActivity
import picklab.backend.activity.domain.repository.ActivityRepository
import picklab.backend.common.model.BusinessException
import picklab.backend.common.model.ErrorCode
import java.time.LocalDate

@Service
class AdminActivityCommandService(
    private val activityRepository: ActivityRepository,
    private val registration: ActivityRegistrationService,
    private val files: ActivityAssetService,
) {
    @Transactional
    fun create(form: AdminActivityForm): Long {
        val command = form.toCommand(LocalDate.now())
        files.validateAttachments(form)
        val activity = registration.prepare(command)
        form.applySelections(activity)
        return registration.register(command, activity)
    }

    @Transactional
    fun update(
        id: Long,
        form: AdminActivityForm,
    ) {
        val target = mustFindForUpdate(id)
        if (target.activityType != form.type.discriminator) throw BusinessException(ErrorCode.INVALID_INPUT_VALUE)

        val command = form.toCommand(LocalDate.now())
        files.validateAttachments(form)
        val updated = registration.prepare(command)
        copyFields(target, updated)
        form.applySelections(target)
        registration.replaceReferences(target, command)
    }

    @Transactional
    fun changeVisibility(
        id: Long,
        visible: Boolean,
    ) {
        mustFindForUpdate(id).visible = visible
    }

    @Transactional
    fun delete(id: Long) {
        mustFindForUpdate(id).delete()
    }

    private fun mustFindForUpdate(id: Long): Activity =
        activityRepository.findForUpdate(id) ?: throw BusinessException(ErrorCode.ADMIN_ACTIVITY_NOT_FOUND)

    private fun copyFields(
        target: Activity,
        updated: Activity,
    ) {
        target.title = updated.title
        target.organizer = updated.organizer
        target.organizerType = updated.organizerType
        target.targetAudience = updated.targetAudience
        target.recruitmentStartDate = updated.recruitmentStartDate
        target.recruitmentEndDate = updated.recruitmentEndDate
        target.recruitmentEndType = updated.recruitmentEndType
        target.startDate = updated.startDate
        target.endDate = updated.endDate
        target.status = updated.status
        target.duration = updated.duration
        target.activityHomepageUrl = updated.activityHomepageUrl
        target.activityApplicationUrl = updated.activityApplicationUrl
        target.activityThumbnailUrl = updated.activityThumbnailUrl
        target.description = updated.description
        target.benefit = updated.benefit
        target.activityGroup = updated.activityGroup

        when (target) {
            is ExternalActivity -> {
                updated as ExternalActivity
                target.activityField = updated.activityField
                target.location = updated.location
            }
            is SeminarActivity -> target.location = (updated as SeminarActivity).location
            is EducationActivity -> {
                updated as EducationActivity
                target.location = updated.location
                target.cost = updated.cost
                target.costType = updated.costType
                target.format = updated.format
            }
            is CompetitionActivity -> {
                updated as CompetitionActivity
                target.domain = updated.domain
                target.cost = updated.cost
            }
        }
    }
}
