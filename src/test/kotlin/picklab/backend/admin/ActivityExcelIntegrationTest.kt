package picklab.backend.admin

import org.apache.poi.ss.usermodel.CellType
import org.apache.poi.xssf.usermodel.XSSFWorkbook
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.http.HttpHeaders
import org.springframework.http.MediaType
import org.springframework.mock.web.MockMultipartFile
import org.springframework.test.context.TestPropertySource
import org.springframework.test.web.servlet.get
import org.springframework.test.web.servlet.multipart
import org.springframework.test.web.servlet.post
import picklab.backend.activity.domain.entity.CompetitionActivity
import picklab.backend.activity.domain.entity.SeminarActivity
import picklab.backend.activity.domain.enums.ActivityType
import picklab.backend.activity.domain.enums.LocationType
import picklab.backend.activity.domain.enums.ParticipantType
import picklab.backend.activity.domain.enums.RecruitmentEndType
import picklab.backend.activity.domain.enums.RecruitmentStatus
import picklab.backend.activity.domain.repository.ActivityRepository
import picklab.backend.admin.activity.excel.ActivityExcelReportRequest
import picklab.backend.admin.activity.excel.ActivityExcelReportRow
import picklab.backend.admin.activity.excel.ActivityExcelRow
import picklab.backend.admin.activity.excel.ActivityExcelRows
import picklab.backend.admin.activity.excel.ActivityExcelSheet
import picklab.backend.admin.activity.excel.ActivityExcelValidation
import picklab.backend.admin.auth.AdminAccount
import picklab.backend.admin.auth.AdminAccountRepository
import picklab.backend.auth.infrastructure.AccessTokenProvider
import picklab.backend.job.domain.JobCategoryRepository
import picklab.backend.job.domain.entity.JobCategory
import picklab.backend.job.domain.enums.JobGroup
import picklab.backend.template.IntegrationTest
import java.io.ByteArrayOutputStream
import java.time.LocalDateTime
import picklab.backend.admin.activity.excel.ActivityExcelColumn as Column

@TestPropertySource(properties = ["jwt.access.expiration=60000"])
class ActivityExcelIntegrationTest : IntegrationTest() {
    @Autowired
    lateinit var adminAccounts: AdminAccountRepository

    @Autowired
    lateinit var tokens: AccessTokenProvider

    @Autowired
    lateinit var activities: ActivityRepository

    @Autowired
    lateinit var jobs: JobCategoryRepository

    private lateinit var bearer: String

    @BeforeEach
    fun setUp() {
        cleanUp.all()
        val admin = adminAccounts.save(AdminAccount(loginId = "excel-operator", passwordHash = "unused"))
        bearer = "Bearer ${tokens.generateAdminToken(admin.id)}"
        jobs.save(JobCategory(JobGroup.DEVELOPMENT))
    }

    @Test
    fun `공고 양식 다운로드는 관리자 권한이 필요하고 작성 예시는 업로드에서 제외한다`() {
        mockMvc.get("$EXCEL_PATH/template").andExpect { status { isUnauthorized() } }
        val bytes = template()
        XSSFWorkbook(bytes.inputStream()).use { workbook ->
            assertThat(
                workbook
                    .sheetIterator()
                    .asSequence()
                    .map { it.sheetName }
                    .toList(),
            ).containsExactly("작성 가이드", "대외활동", "강연·세미나", "교육", "공모전·해커톤")
            assertThat(workbook.getSheet("대외활동").dataValidations).isNotEmpty()
        }
        mockMvc
            .multipart("$EXCEL_PATH/validate") {
                header(HttpHeaders.AUTHORIZATION, bearer)
                file(attachment(bytes))
            }.andExpect {
                status { isOk() }
                jsonPath("$.data.total") { value(0) }
            }
    }

    @Test
    fun `엑셀 미리보기에서 오류를 확인하고 수정한 행을 선택해 일괄 등록한다`() {
        val hidden = sample(title = "숨김 공고", rowNumber = 3)
        val invalid = sample(title = "공개 공고", rowNumber = 5, applicationUrl = "잘못된 주소", visible = "Y")
        val upload = workbookWith(hidden, invalid)

        mockMvc
            .multipart("$EXCEL_PATH/validate") {
                header(HttpHeaders.AUTHORIZATION, bearer)
                file(upload)
            }.andExpect {
                status { isOk() }
                jsonPath("$.data.total") { value(2) }
                jsonPath("$.data.valid") { value(1) }
                jsonPath("$.data.invalid") { value(1) }
                jsonPath("$.data.rows[1].row.row_number") { value(5) }
                jsonPath("$.data.rows[1].errors[0].column") { value("APPLICATION_URL") }
            }

        val fixed = invalid.copy(values = invalid.values + (Column.APPLICATION_URL to "https://apply.example.com"))
        mockMvc
            .post("$EXCEL_PATH/validate-row") {
                header(HttpHeaders.AUTHORIZATION, bearer)
                contentType = MediaType.APPLICATION_JSON
                content = mapper.writeValueAsBytes(fixed)
            }.andExpect {
                status { isOk() }
                jsonPath("$.data.errors") { isEmpty() }
                jsonPath("$.data.form.visible") { value(true) }
            }

        register(hidden, invalid).andExpect {
            status { isBadRequest() }
            jsonPath("$.errors[0].field") { value("강연·세미나[5].APPLICATION_URL") }
        }
        assertThat(activities.count()).isZero()

        register(hidden, fixed).andExpect {
            status { isOk() }
            jsonPath("$.data.registered_count") { value(2) }
        }
        val saved = activities.findAll().associateBy { it.title }
        assertThat(saved.getValue("숨김 공고").visible).isFalse()
        val public = saved.getValue("공개 공고") as SeminarActivity
        assertThat(public.visible).isTrue()
        assertThat(public.targetAudience).isEqualTo(ParticipantType.UNIVERSITY_STUDENT)
        assertThat(public.location).isEqualTo(LocationType.SEOUL_INCHEON)
        assertThat(public.seminarStartsAt).isEqualTo(LocalDateTime.of(2027, 3, 12, 19, 0))
        assertThat(public.seminarEndsAt).isEqualTo(LocalDateTime.of(2027, 3, 12, 21, 0))
    }

    @Test
    fun `엑셀에서 상시모집 공고를 마감일 없이 등록한다`() {
        val row = sample(title = "상시모집 공고", rowNumber = 3)
        val alwaysOpen = row.copy(values = row.values + (Column.RECRUITMENT_END to "상시모집"))

        mockMvc
            .multipart("$EXCEL_PATH/validate") {
                header(HttpHeaders.AUTHORIZATION, bearer)
                file(workbookWith(alwaysOpen))
            }.andExpect {
                status { isOk() }
                jsonPath("$.data.valid") { value(1) }
                jsonPath("$.data.rows[0].form.recruitment_end_type") { value("ALWAYS_OPEN") }
            }

        register(alwaysOpen).andExpect { status { isOk() } }
        val saved = activities.findAll().single()
        assertThat(saved.recruitmentEndType).isEqualTo(RecruitmentEndType.ALWAYS_OPEN)
        assertThat(saved.recruitmentEndDate).isNull()
        assertThat(saved.status).isEqualTo(RecruitmentStatus.OPEN)
    }

    @Test
    fun `DB에 없는 직무 태그는 행별 오류로 안내하고 일괄 저장 전에 거절한다`() {
        val first = sample(title = "첫 공고", rowNumber = 3)
        val second = sample(title = "둘째 공고", rowNumber = 4)
        val missingJob = second.copy(values = second.values + (Column.JOB_TAGS to "디자인"))

        mockMvc
            .multipart("$EXCEL_PATH/validate") {
                header(HttpHeaders.AUTHORIZATION, bearer)
                file(workbookWith(first, missingJob))
            }.andExpect {
                status { isOk() }
                jsonPath("$.data.valid") { value(1) }
                jsonPath("$.data.invalid") { value(1) }
                jsonPath("$.data.rows[1].errors[0].column") { value("JOB_TAGS") }
            }

        register(first, missingJob).andExpect {
            status { isBadRequest() }
            jsonPath("$.errors[0].field") { value("강연·세미나[4].JOB_TAGS") }
        }
        assertThat(activities.count()).isZero()
    }

    @Test
    fun `교육기간을 활동 날짜로 계산하고 시상규모는 입력한 금액을 저장한다`() {
        val education = ActivityExcelSheet.EDUCATION
        val educationValues =
            education.columns.associateWith { it.sample } +
                mapOf(
                    Column.START_DATE to "2027.03.01",
                    Column.END_DATE to "2027.04.07",
                    Column.JOB_TAGS to "개발",
                )
        val competition = ActivityExcelSheet.COMPETITION
        val competitionValues =
            competition.columns.associateWith { it.sample } +
                mapOf(Column.AWARD_AMOUNT to "7250000", Column.JOB_TAGS to "개발")

        register(
            ActivityExcelRow(education.type, 3, educationValues),
            ActivityExcelRow(competition.type, 3, competitionValues),
        ).andExpect { status { isOk() } }

        val saved = activities.findAll().associateBy { it.activityType }
        assertThat(saved.getValue(education.type.discriminator).duration).isEqualTo(37)
        val savedCompetition = saved.getValue(competition.type.discriminator) as CompetitionActivity
        assertThat(savedCompetition.cost).isEqualTo(7_250_000)
        assertThat(savedCompetition.firstPrize).isEqualTo(3_000_000)
    }

    @Test
    fun `오류 내역 엑셀은 모든 시트의 정상 행과 수정된 오류 행을 함께 출력한다`() {
        val invalid = sample(title = "오류 공고", rowNumber = 5, applicationUrl = "잘못된 주소")
        val education = ActivityExcelSheet.EDUCATION
        val values = education.columns.associateWith { it.sample } + mapOf(Column.TITLE to "정상 교육 공고", Column.JOB_TAGS to "개발")
        val valid = ActivityExcelRow(education.type, 5, values)
        val workbookBytes = workbookWith(invalid, valid).bytes
        val upload =
            XSSFWorkbook(workbookBytes.inputStream()).use { workbook ->
                workbook
                    .getSheet("강연·세미나")
                    .getRow(4)
                    .getCell(11)
                    .cellFormula = "1+1"
                attachment(write(workbook))
            }
        val previewResponse =
            mockMvc
                .multipart("$EXCEL_PATH/validate") {
                    header(HttpHeaders.AUTHORIZATION, bearer)
                    file(upload)
                }.andExpect { status { isOk() } }
                .andReturn()
                .response
        val previewData = mapper.readTree(previewResponse.contentAsByteArray).path("data")
        val preview = mapper.treeToValue(previewData, ActivityExcelValidation::class.java)
        assertThat(preview.valid).isEqualTo(1)
        assertThat(preview.invalid).isEqualTo(1)
        val rows =
            preview.rows.map { result ->
                if (result.row.type == ActivityType.SEMINAR) {
                    val edited = result.row.copy(values = result.row.values + (Column.APPLICATION_URL to "https://apply.example.com"))
                    val errors = result.errors.filter { it.column != Column.APPLICATION_URL }
                    ActivityExcelReportRow(edited, errors)
                } else {
                    ActivityExcelReportRow(result.row, result.errors)
                }
            }
        val request = ActivityExcelReportRequest(rows)
        val response =
            mockMvc
                .post("$EXCEL_PATH/errors") {
                    header(HttpHeaders.AUTHORIZATION, bearer)
                    contentType = MediaType.APPLICATION_JSON
                    content = mapper.writeValueAsBytes(request)
                }.andExpect { status { isOk() } }
                .andReturn()
                .response
        XSSFWorkbook(response.contentAsByteArray.inputStream()).use { workbook ->
            val sheet = workbook.getSheet("강연·세미나")
            assertThat(sheet.getRow(0).getCell(16).stringCellValue).isEqualTo("오류 내용")
            assertThat(sheet.getRow(4).getCell(9).stringCellValue).isEqualTo("https://apply.example.com")
            assertThat(sheet.getRow(4).getCell(11).cellType).isEqualTo(CellType.STRING)
            assertThat(sheet.getRow(4).getCell(11).stringCellValue).isEqualTo("=1+1")
            assertThat(sheet.getRow(4).getCell(16).stringCellValue).contains("상세 내용").doesNotContain("지원하기 링크")

            val educationRow = workbook.getSheet(education.sheetName).getRow(4)
            assertThat(educationRow.getCell(0).stringCellValue).isEqualTo("정상 교육 공고")
            assertThat(educationRow.getCell(education.columns.size).stringCellValue).isEmpty()
        }
    }

    private fun template(): ByteArray =
        mockMvc
            .get("$EXCEL_PATH/template") { header(HttpHeaders.AUTHORIZATION, bearer) }
            .andExpect { status { isOk() } }
            .andReturn()
            .response.contentAsByteArray

    private fun register(vararg rows: ActivityExcelRow) =
        mockMvc.post("$EXCEL_PATH/register") {
            header(HttpHeaders.AUTHORIZATION, bearer)
            contentType = MediaType.APPLICATION_JSON
            content = mapper.writeValueAsBytes(ActivityExcelRows(rows.toList()))
        }

    private fun workbookWith(vararg rows: ActivityExcelRow): MockMultipartFile =
        XSSFWorkbook(template().inputStream()).use { workbook ->
            rows.forEach { data ->
                val layout = ActivityExcelSheet.forType(data.type)
                val sheet = workbook.getSheet(layout.sheetName)
                val row = sheet.createRow(data.rowNumber - 1)
                layout.columns.forEachIndexed { index, column ->
                    data.values[column]?.let { row.createCell(index).setCellValue(it) }
                }
            }
            attachment(write(workbook))
        }

    private fun write(workbook: XSSFWorkbook): ByteArray =
        ByteArrayOutputStream().use {
            workbook.write(it)
            it.toByteArray()
        }

    private fun attachment(bytes: ByteArray): MockMultipartFile = MockMultipartFile("file", "activities.xlsx", XLSX_TYPE, bytes)

    private fun sample(
        title: String,
        rowNumber: Int,
        applicationUrl: String = "https://apply.example.com",
        visible: String = "",
    ): ActivityExcelRow {
        val values =
            ActivityExcelSheet.SEMINAR.columns.associateWith { it.sample } +
                mapOf(
                    Column.TITLE to title,
                    Column.JOB_TAGS to "개발",
                    Column.AUDIENCES to "대학생, 직장인/일반인",
                    Column.LOCATIONS to "서울/인천, 제주",
                    Column.APPLICATION_URL to applicationUrl,
                    Column.VISIBLE to visible,
                )
        return ActivityExcelRow(ActivityType.SEMINAR, rowNumber, values)
    }

    private companion object {
        const val EXCEL_PATH = "/v1/admin/activities/excel"
        const val XLSX_TYPE = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
    }
}
