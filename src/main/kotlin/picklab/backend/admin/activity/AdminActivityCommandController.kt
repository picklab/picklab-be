package picklab.backend.admin.activity

import io.swagger.v3.oas.annotations.Operation
import io.swagger.v3.oas.annotations.tags.Tag
import jakarta.validation.Valid
import jakarta.validation.constraints.NotNull
import org.springframework.web.bind.annotation.DeleteMapping
import org.springframework.web.bind.annotation.PatchMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.PutMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController
import picklab.backend.common.model.ResponseWrapper
import picklab.backend.common.model.SuccessCode

@Tag(name = "공고")
@RestController
@RequestMapping("/v1/admin/activities")
class AdminActivityCommandController(
    private val activityService: AdminActivityCommandService,
) {
    @Operation(summary = "공고 등록")
    @PostMapping
    fun create(
        @Valid @RequestBody form: AdminActivityForm,
    ): ResponseWrapper<Long> = ResponseWrapper.success(SuccessCode.CREATE_ACTIVITY, activityService.create(form))

    @Operation(summary = "공고 수정")
    @PutMapping("/{id}")
    fun update(
        @PathVariable id: Long,
        @Valid @RequestBody form: AdminActivityForm,
    ): ResponseWrapper<Unit> {
        activityService.update(id, form)
        return ResponseWrapper.success(SuccessCode.ADMIN_ACTIVITY_UPDATED)
    }

    @Operation(summary = "공고 노출 상태 변경")
    @PatchMapping("/{id}/visibility")
    fun visibility(
        @PathVariable id: Long,
        @Valid @RequestBody body: AdminActivityVisibility,
    ): ResponseWrapper<Unit> {
        activityService.changeVisibility(id, checkNotNull(body.visible))
        return ResponseWrapper.success(SuccessCode.ADMIN_ACTIVITY_UPDATED)
    }

    @Operation(summary = "공고 삭제")
    @DeleteMapping("/{id}")
    fun delete(
        @PathVariable id: Long,
    ): ResponseWrapper<Unit> {
        activityService.delete(id)
        return ResponseWrapper.success(SuccessCode.ADMIN_ACTIVITY_DELETED)
    }
}

data class AdminActivityVisibility(
    @field:NotNull
    val visible: Boolean?,
)
