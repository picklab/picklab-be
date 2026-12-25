package picklab.backend.admin.activity.excel

import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import org.springframework.web.multipart.MultipartFile
import picklab.backend.admin.activity.AdminActivityCommandService
import picklab.backend.common.model.BusinessException
import picklab.backend.common.model.ErrorCode
import picklab.backend.common.model.ErrorField
import picklab.backend.job.domain.service.JobService

@Service
internal class ActivityExcelService(
    private val workbook: ActivityExcelWorkbook,
    private val validator: ActivityExcelRowValidator,
    private val activities: AdminActivityCommandService,
    private val jobs: JobService,
) {
    fun template(): ByteArray = workbook.template()

    fun validate(file: MultipartFile): ActivityExcelValidation {
        val results =
            validateWorkbook(file).map { result ->
                val preview = result.row.copy(values = result.row.values.mapValues { (_, value) -> value.trim().take(2001) })
                result.copy(row = preview)
            }
        val valid = results.count { it.errors.isEmpty() }
        return ActivityExcelValidation(results.size, valid, results.size - valid, results)
    }

    fun validateRow(row: ActivityExcelRow): ActivityExcelRowResult = validator.validate(row, jobs.getRegisteredJobGroups())

    fun errorReport(request: ActivityExcelReportRequest): ByteArray {
        val rows = request.rows.filterNotNull().distinctBy { it.row.type to it.row.rowNumber }
        if (rows.size != request.rows.size) throw BusinessException(ErrorCode.INVALID_INPUT_VALUE)
        return workbook.errorReport(rows)
    }

    @Transactional
    fun register(request: ActivityExcelRows): ActivityExcelRegistration {
        val rows = request.rows.filterNotNull().distinctBy { it.type to it.rowNumber }
        if (rows.size != request.rows.size) throw BusinessException(ErrorCode.INVALID_INPUT_VALUE)

        val registeredJobGroups = jobs.getRegisteredJobGroups()
        val results = rows.map { validator.validate(it, registeredJobGroups) }
        val errors =
            results.flatMap { result ->
                result.errors.map { error ->
                    ErrorField("${result.sheetName}[${result.row.rowNumber}].${error.column.name}", error.message)
                }
            }
        if (errors.isNotEmpty()) throw ActivityExcelRegistrationException(errors)

        val ids = results.map { activities.create(checkNotNull(it.form)) }
        return ActivityExcelRegistration(ids)
    }

    private fun validateWorkbook(file: MultipartFile): List<ActivityExcelRowResult> {
        val rows = workbook.read(file)
        if (rows.isEmpty()) return emptyList()

        val registeredJobGroups = jobs.getRegisteredJobGroups()
        return rows.map { validator.validate(it.row, registeredJobGroups, it.errors) }
    }
}

internal class ActivityExcelRegistrationException(
    val errors: List<ErrorField>,
) : RuntimeException()
