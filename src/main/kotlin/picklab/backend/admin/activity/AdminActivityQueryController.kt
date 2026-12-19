package picklab.backend.admin.activity

import jakarta.validation.Valid
import org.springdoc.core.annotations.ParameterObject
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController
import picklab.backend.admin.activity.application.query.AdminActivityDetail
import picklab.backend.admin.activity.application.query.AdminActivityFilter
import picklab.backend.admin.activity.application.query.AdminActivityQueryService
import picklab.backend.admin.activity.application.query.AdminActivitySummary
import picklab.backend.common.model.PageResponse
import picklab.backend.common.model.ResponseWrapper
import picklab.backend.common.model.SuccessCode

@RestController
@RequestMapping("/v1/admin/activities")
class AdminActivityQueryController(
    private val adminActivityQueryService: AdminActivityQueryService,
) {
    @GetMapping
    fun list(
        @Valid @ParameterObject filter: AdminActivityFilter,
    ): ResponseWrapper<PageResponse<AdminActivitySummary>> =
        ResponseWrapper.success(SuccessCode.GET_ACTIVITIES, adminActivityQueryService.list(filter))

    @GetMapping("/{id}")
    fun detail(
        @PathVariable id: Long,
    ): ResponseWrapper<AdminActivityDetail> = ResponseWrapper.success(SuccessCode.GET_ACTIVITY_DETAIL, adminActivityQueryService.detail(id))
}
