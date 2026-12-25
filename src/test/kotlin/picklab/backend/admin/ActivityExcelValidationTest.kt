package picklab.backend.admin

import org.apache.poi.xssf.usermodel.XSSFWorkbook
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import org.springframework.mock.web.MockMultipartFile
import picklab.backend.admin.activity.excel.ActivityExcelRow
import picklab.backend.admin.activity.excel.ActivityExcelRowValidator
import picklab.backend.admin.activity.excel.ActivityExcelSheet
import picklab.backend.admin.activity.excel.ActivityExcelWorkbook
import picklab.backend.common.model.BusinessException
import picklab.backend.common.model.ErrorCode
import picklab.backend.job.domain.enums.JobGroup
import java.io.ByteArrayOutputStream
import picklab.backend.admin.activity.excel.ActivityExcelColumn as Column

class ActivityExcelValidationTest {
    private val workbooks = ActivityExcelWorkbook()
    private val validator = ActivityExcelRowValidator()
    private val jobGroups = JobGroup.entries.toSet()

    @Test
    fun `작성 예시는 네 가지 유형 모두 검증을 통과한다`() {
        ActivityExcelSheet.entries.forEach { layout ->
            val example = ActivityExcelRow(layout.type, 3, layout.columns.associateWith(layout::sampleValue))
            assertThat(validator.validate(example, jobGroups).errors).describedAs(layout.sheetName).isEmpty()
        }
    }

    @Test
    fun `작성 가이드 A3 셀에서 AI 변환 프롬프트 전체를 복사할 수 있다`() {
        XSSFWorkbook(workbooks.template().inputStream()).use { workbook ->
            val guide = workbook.getSheet("작성 가이드")
            val prompt = guide.getRow(2).getCell(0).stringCellValue
            assertThat(prompt).contains("실제 데이터는 유형에 맞는 시트의 3행부터", "상시모집", "3000000", "교육 참여방식", "공모 분야")
        }
    }

    @Test
    fun `유료 온라인 교육은 금액을 입력하고 모임지역을 비워야 한다`() {
        val layout = ActivityExcelSheet.EDUCATION
        val values =
            layout.columns.associateWith { it.sample } +
                mapOf(
                    Column.EDUCATION_FORMAT to "온라인",
                    Column.EDUCATION_COST_TYPE to "유료",
                    Column.EDUCATION_COST to "",
                    Column.START_DATE to "2027.02.30",
                )

        val result = validator.validate(ActivityExcelRow(layout.type, 3, values), jobGroups)
        assertThat(result.form).isNull()
        assertThat(result.errors.map { it.column }).containsExactlyInAnyOrder(Column.EDUCATION_COST, Column.LOCATIONS, Column.START_DATE)
    }

    @Test
    fun `시상규모에 금액 구간을 입력하면 오류로 표시한다`() {
        val layout = ActivityExcelSheet.COMPETITION
        val values = layout.columns.associateWith { it.sample } + (Column.AWARD_AMOUNT to "500만원~1000만원")
        val result = validator.validate(ActivityExcelRow(layout.type, 3, values), jobGroups)

        assertThat(result.errors.map { it.column }).containsExactly(Column.AWARD_AMOUNT)
    }

    @Test
    fun `상시모집 공고의 활동 종료일도 필수다`() {
        val layout = ActivityExcelSheet.EXTRACURRICULAR
        val values = layout.columns.associateWith { it.sample } + mapOf(Column.RECRUITMENT_END to "상시모집", Column.END_DATE to "")
        val result = validator.validate(ActivityExcelRow(layout.type, 3, values), jobGroups)

        assertThat(result.errors.map { it.column }).containsExactly(Column.END_DATE)
    }

    @Test
    fun `서로 다른 시트의 입력 건수가 합계 300건을 초과하면 거절한다`() {
        val bytes =
            XSSFWorkbook(workbooks.template().inputStream()).use { workbook ->
                val seminar = workbook.getSheet("강연·세미나")
                for (index in 2..301) seminar.createRow(index).createCell(0).setCellValue("강연")
                workbook
                    .getSheet("교육")
                    .createRow(2)
                    .createCell(0)
                    .setCellValue("교육")
                ByteArrayOutputStream().use {
                    workbook.write(it)
                    it.toByteArray()
                }
            }

        val failure =
            assertThrows<BusinessException> {
                workbooks.read(MockMultipartFile("file", "activities.xlsx", null, bytes))
            }
        assertThat(failure.errorCode).isEqualTo(ErrorCode.ACTIVITY_EXCEL_ROW_LIMIT_EXCEEDED)
    }
}
