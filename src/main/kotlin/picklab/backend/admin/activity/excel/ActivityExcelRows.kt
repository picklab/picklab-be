package picklab.backend.admin.activity.excel

import io.swagger.v3.oas.annotations.media.Schema
import jakarta.validation.Valid
import jakarta.validation.constraints.Max
import jakarta.validation.constraints.Min
import jakarta.validation.constraints.Size
import picklab.backend.activity.domain.enums.ActivityType
import picklab.backend.admin.activity.AdminActivityForm

data class ActivityExcelRow(
    val type: ActivityType,
    @field:Min(FIRST_DATA_ROW_NUMBER)
    @field:Max(EXCEL_LAST_ROW_NUMBER)
    val rowNumber: Int,
    @field:Schema(
        description = "입력 항목별 셀 문자열입니다. 업로드 검증 결과에서 내려온 키와 값을 행 수정에 사용합니다.",
        example = """{"TITLE":"서포터즈 모집","AUDIENCES":"대학생, 직장인/일반인","VISIBLE":"N"}""",
    )
    val values: Map<ActivityExcelColumn, String>,
)

data class ActivityExcelRows(
    @field:Valid
    @field:Size(min = 1, max = MAX_EXCEL_ROWS)
    val rows: List<ActivityExcelRow?>,
)

data class ActivityExcelRowError(
    val column: ActivityExcelColumn,
    val message: String,
)

data class ActivityExcelReportRequest(
    @field:Valid
    @field:Size(max = MAX_EXCEL_ROWS)
    @field:Schema(description = "업로드한 전체 데이터의 행 목록입니다. 정상 행은 errors를 빈 배열로 보냅니다.")
    val rows: List<ActivityExcelReportRow?>,
)

data class ActivityExcelReportRow(
    @field:Valid
    val row: ActivityExcelRow,
    val errors: List<ActivityExcelRowError?>,
)

data class ActivityExcelRowResult(
    val row: ActivityExcelRow,
    val sheetName: String,
    val form: AdminActivityForm?,
    val errors: List<ActivityExcelRowError>,
)

data class ActivityExcelValidation(
    val total: Int,
    val valid: Int,
    val invalid: Int,
    val rows: List<ActivityExcelRowResult>,
)

data class ActivityExcelRegistration(
    val activityIds: List<Long>,
) {
    val registeredCount: Int get() = activityIds.size
}
