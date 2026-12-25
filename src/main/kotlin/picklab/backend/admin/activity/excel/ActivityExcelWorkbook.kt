package picklab.backend.admin.activity.excel

import org.apache.poi.ooxml.POIXMLException
import org.apache.poi.ss.SpreadsheetVersion
import org.apache.poi.ss.usermodel.Cell
import org.apache.poi.ss.usermodel.CellType
import org.apache.poi.ss.usermodel.DateUtil
import org.apache.poi.ss.usermodel.Row
import org.apache.poi.ss.usermodel.VerticalAlignment
import org.apache.poi.ss.util.CellRangeAddressList
import org.apache.poi.ss.util.NumberToTextConverter
import org.apache.poi.xssf.usermodel.XSSFSheet
import org.apache.poi.xssf.usermodel.XSSFWorkbook
import org.springframework.stereotype.Component
import org.springframework.web.multipart.MultipartFile
import picklab.backend.common.model.BusinessException
import picklab.backend.common.model.ErrorCode
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.util.zip.ZipInputStream
import picklab.backend.admin.activity.excel.ActivityExcelColumn as Column

@Component
internal class ActivityExcelWorkbook {
    fun template(): ByteArray = buildWorkbook()

    fun errorReport(results: List<ActivityExcelReportRow>): ByteArray = buildWorkbook(results)

    fun read(file: MultipartFile): List<UploadedExcelRow> {
        if (file.originalFilename?.endsWith(".xlsx", ignoreCase = true) != true) {
            throw BusinessException(ErrorCode.UNSUPPORTED_FILE_EXTENSION)
        }
        if (file.size > MAX_EXCEL_BYTES) throw BusinessException(ErrorCode.FILE_SIZE_EXCEEDED)
        if (file.isEmpty) invalidTemplate()

        return try {
            val bytes = file.bytes
            checkArchiveSize(bytes)
            XSSFWorkbook(ByteArrayInputStream(bytes)).use(::readRows)
        } catch (_: IOException) {
            invalidTemplate()
        } catch (_: POIXMLException) {
            invalidTemplate()
        } catch (_: IllegalArgumentException) {
            invalidTemplate()
        }
    }

    private fun readRows(workbook: XSSFWorkbook): List<UploadedExcelRow> {
        val expectedNames = ActivityExcelSheet.entries.map { it.sheetName }.toSet() + GUIDE_SHEET_NAME
        if (workbook.isMacroEnabled ||
            workbook
                .sheetIterator()
                .asSequence()
                .map { it.sheetName }
                .toSet() != expectedNames
        ) {
            invalidTemplate()
        }
        val rows = mutableListOf<UploadedExcelRow>()
        ActivityExcelSheet.entries.forEach { layout ->
            val sheet = workbook.getSheet(layout.sheetName)
            val headers = sheet.getRow(0) ?: invalidTemplate()
            val correctHeaders =
                layout.columns.withIndex().all { (index, column) ->
                    val header = headers.getCell(index)
                    header?.cellType == CellType.STRING && header.stringCellValue == column.header
                }
            if (!correctHeaders || headers.hasExtraValues(layout.columns.size)) invalidTemplate()

            for (row in sheet) {
                if (row.rowNum + 1 < FIRST_DATA_ROW_NUMBER) continue
                if (row.hasExtraValues(layout.columns.size)) invalidTemplate()
                val values = mutableMapOf<Column, String>()
                val errors = mutableListOf<ActivityExcelRowError>()
                layout.columns.forEachIndexed { index, column ->
                    val cell = row.getCell(index) ?: return@forEachIndexed
                    if (cell.cellType == CellType.FORMULA || cell.cellType == CellType.ERROR) {
                        errors += ActivityExcelRowError(column, "수식 또는 오류가 아닌 값을 입력해 주세요.")
                    }
                    val value = cell.asText(column)
                    if (value.isNotBlank()) values[column] = value
                }
                if (values.isEmpty() && errors.isEmpty()) continue
                if (rows.size == MAX_EXCEL_ROWS) throw BusinessException(ErrorCode.ACTIVITY_EXCEL_ROW_LIMIT_EXCEEDED)
                rows += UploadedExcelRow(ActivityExcelRow(layout.type, row.rowNum + 1, values), errors)
            }
        }
        return rows
    }

    private fun Cell.asText(column: Column): String =
        when (cellType) {
            CellType.STRING -> stringCellValue
            CellType.NUMERIC ->
                if (column in dateColumns && DateUtil.isCellDateFormatted(this)) {
                    localDateTimeCellValue.toLocalDate().format(excelDateFormat)
                } else {
                    NumberToTextConverter.toText(numericCellValue)
                }
            CellType.FORMULA -> "=$cellFormula"
            CellType.ERROR -> "#오류"
            CellType.BOOLEAN -> booleanCellValue.toString()
            else -> ""
        }

    private fun Row.hasExtraValues(columnCount: Int): Boolean =
        any { cell ->
            cell.columnIndex >= columnCount &&
                cell.cellType != CellType.BLANK &&
                !(cell.cellType == CellType.STRING && cell.stringCellValue.isBlank())
        }

    private fun buildWorkbook(results: List<ActivityExcelReportRow>? = null): ByteArray =
        XSSFWorkbook().use { workbook ->
            writeGuide(workbook.createSheet(GUIDE_SHEET_NAME))
            val textStyle = workbook.createCellStyle().apply { dataFormat = workbook.createDataFormat().getFormat("@") }
            ActivityExcelSheet.entries.forEach { layout ->
                val sheet = workbook.createSheet(layout.sheetName)
                val header = sheet.createRow(0)
                val example = sheet.createRow(1)
                sheet.createFreezePane(0, 2)
                layout.columns.forEachIndexed { index, column ->
                    sheet.setDefaultColumnStyle(index, textStyle)
                    sheet.setColumnWidth(index, 24 * 256)
                    header.createCell(index).setCellValue(column.header)
                    example.createCell(index).setCellValue(layout.sampleValue(column))
                    if (results == null) {
                        ActivityExcelOptions.dropdowns[column]?.let { sheet.addDropdown(index, it) }
                    }
                }
                if (results != null) {
                    header.createCell(layout.columns.size).setCellValue("오류 내용")
                    sheet.setColumnWidth(layout.columns.size, 60 * 256)
                    results.filter { it.row.type == layout.type }.forEach { result ->
                        val row = sheet.createRow(result.row.rowNumber - 1)
                        layout.columns.forEachIndexed { index, column ->
                            result.row.values[column]?.let { row.createCell(index).setCellValue(it.take(maxCellTextLength)) }
                        }
                        val messages =
                            result.errors
                                .filterNotNull()
                                .distinctBy { it.column }
                                .joinToString("\n") { error ->
                                    "${error.column.header} - ${error.message.take(MAX_REPORT_ERROR_LENGTH)}"
                                }
                        row.createCell(layout.columns.size).setCellValue(messages)
                    }
                }
            }
            ByteArrayOutputStream().use { output ->
                workbook.write(output)
                output.toByteArray()
            }
        }

    private fun writeGuide(sheet: XSSFSheet) {
        val prompt =
            """
            Picklab 공고 일괄 등록 양식에 맞춰 데이터를 작성해줘.

            - 시트 이름, 열 순서, 1행 제목과 2행 예시를 유지해줘. 실제 데이터는 유형에 맞는 시트의 3행부터 넣어줘. 파일당 최대 300건, 10MB야.
            - 공통 필수 항목은 활동명, 주최기관/단체명, 주최기관 유형, 참여대상, 모집 시작일·마감일, 활동 시작일·종료일, 관련직무 태그, 지원하기 링크야.
            - 날짜는 YYYY.MM.DD로 써줘. 연도와 월만 있으면 시작일은 그달 1일, 종료일은 그달 말일로 써줘. 상시모집은 모집 마감일에 상시모집을 넣어줘.
            - 활동명은 50자, 주최기관은 100자, 상세 내용은 2000자까지야. 링크는 255자 이내의 http:// 또는 https:// 주소로 써줘. 노출 여부는 N으로 써줘.
            - 대외활동은 활동분야와 모임지역이 필수야.
            - 강연·세미나는 모임지역이 필수야. 강연 일시와 장소는 선택이고, 일시를 넣을 때는 YYYY.MM.DD HH:MM~HH:MM 형식이야.
            - 교육은 참여방식과 비용이 필수야. 유료·일부 국비지원은 비용 금액이 필요해. 온라인은 모임지역을 비우고, 오프라인·혼합은 모임지역을 넣어줘.
            - 공모전·해커톤은 공모 분야와 시상규모가 필수야. 1등 상금은 선택이야. 금액은 300만 원 → 3000000처럼 원 단위 숫자로 써줘.
            - 관련직무 태그와 공모 분야는 제목과 본문 근거로 분류해줘. 필수값을 확인하기 어렵거나 포인트 상금처럼 원화로 쓸 수 없으면 그 칸은 비워줘.
            - 참여대상, 관련직무 태그, 모임지역, 공모 분야의 복수 값은 쉼표로 구분해줘. 선택값은 아래 표기를 그대로 사용해줘.
            - 비운 필수값이나 길이를 초과한 항목은 원본 행 번호와 함께 검토 목록으로 알려줘.

            주최기관 유형  ${ActivityExcelOptions.organizerTypes.keys.joinToString(", ")}
            참여대상  ${ActivityExcelOptions.audiences.keys.joinToString(", ")}
            관련직무 태그  ${ActivityExcelOptions.jobGroups.keys.joinToString(", ")}
            활동분야  ${ActivityExcelOptions.activityFields.keys.joinToString(", ")}
            모임지역  ${ActivityExcelOptions.locations.keys.joinToString(", ")}
            교육 참여방식  ${ActivityExcelOptions.educationFormats.keys.joinToString(", ")}
            교육 비용  ${ActivityExcelOptions.educationCosts.keys.joinToString(", ")}
            공모 분야  ${ActivityExcelOptions.domains.keys.joinToString(", ")}
            """.trimIndent()
        val guide =
            listOf(
                "공고 일괄 등록 작성 가이드",
                "AI 변환 프롬프트 · 아래 A3 셀의 내용을 복사해 사용하세요.",
                prompt,
                "유형별 시트의 3행부터 입력해 주세요. 시트 이름과 1행 항목명은 유지하고 2행 예시는 업로드 시 제외됩니다.",
                "파일은 .xlsx 형식, 10MB 이하이며 네 유형 시트의 데이터를 총 300건까지 작성할 수 있습니다.",
                "공통 필수 항목은 활동명부터 지원하기 링크까지입니다. 홈페이지 링크, 상세 내용, 노출 여부는 선택입니다.",
                "날짜는 YYYY.MM.DD, 강연 일시는 YYYY.MM.DD HH:MM~HH:MM 형식입니다. 웹 주소는 http:// 또는 https://로 입력해 주세요.",
                "상시모집 공고는 모집 마감일 칸에 상시모집을 입력해 주세요. 활동 시작일과 종료일은 날짜로 입력해 주세요.",
                "날짜 예시  2027년 2월~6월 → 활동 시작일 2027.02.01 / 활동 종료일 2027.06.30",
                "노출 여부가 Y인 공고만 노출됩니다. N 또는 빈칸은 미노출입니다.",
                "대외활동은 활동분야·모임지역, 강연·세미나는 모임지역이 필수입니다. 강연 일시·장소는 선택입니다.",
                "교육은 참여방식과 비용을 입력해 주세요. 교육기간은 활동 시작일과 종료일로 계산됩니다.",
                "유료·일부 국비지원은 비용 금액이 필요합니다.",
                "온라인 교육은 모임지역을 비워 주세요. 오프라인·혼합 교육은 모임지역을 입력해 주세요.",
                "공모전·해커톤은 공모 분야와 실제 시상규모 금액(원)이 필수입니다. 1등 상금은 선택입니다.",
                "금액은 숫자(원)로 입력해 주세요. 포스터와 지원서 양식은 공고 등록 후 수정 화면에서 추가할 수 있습니다.",
                "금액 예시  300만 원 → 3000000",
                "복수 선택은 아래 허용 값 중에서 쉼표로 구분해 입력해 주세요.",
                "참여대상  ${ActivityExcelOptions.audiences.keys.joinToString(", ")}",
                "관련직무 태그  ${ActivityExcelOptions.jobGroups.keys.joinToString(", ")}",
                "모임지역  ${ActivityExcelOptions.locations.keys.joinToString(", ")}",
                "공모 분야  ${ActivityExcelOptions.domains.keys.joinToString(", ")}",
            )
        sheet.setColumnWidth(0, 100 * 256)
        val style =
            sheet.workbook.createCellStyle().apply {
                wrapText = true
                verticalAlignment = VerticalAlignment.TOP
            }
        guide.forEachIndexed { index, line ->
            sheet.createRow(index).apply {
                heightInPoints = if (index == 2) 390f else 34f
                createCell(0).apply {
                    cellStyle = style
                    setCellValue(line)
                }
            }
        }
    }

    private fun XSSFSheet.addDropdown(
        index: Int,
        options: Set<String>,
    ) {
        val helper = dataValidationHelper
        val constraint = helper.createExplicitListConstraint(options.toTypedArray())
        val range = CellRangeAddressList(FIRST_DATA_ROW_NUMBER.toInt() - 1, EXCEL_LAST_ROW_NUMBER.toInt() - 1, index, index)
        val validation = helper.createValidation(constraint, range)
        validation.showErrorBox = true
        addValidationData(validation)
    }

    private fun checkArchiveSize(bytes: ByteArray) {
        if (bytes.size > MAX_EXCEL_BYTES) throw BusinessException(ErrorCode.FILE_SIZE_EXCEEDED)
        ZipInputStream(ByteArrayInputStream(bytes)).use { zip ->
            val buffer = ByteArray(8192)
            var expanded = 0L
            var entries = 0
            while (zip.nextEntry != null) {
                if (++entries > MAX_ARCHIVE_ENTRIES) invalidTemplate()
                while (true) {
                    val read = zip.read(buffer)
                    if (read == -1) break
                    expanded += read
                    if (expanded > MAX_EXPANDED_BYTES) invalidTemplate()
                }
            }
            if (entries == 0) invalidTemplate()
        }
    }

    private fun invalidTemplate(): Nothing = throw BusinessException(ErrorCode.INVALID_ACTIVITY_EXCEL_TEMPLATE)

    private companion object {
        const val MAX_REPORT_ERROR_LENGTH = 512
        val maxCellTextLength = SpreadsheetVersion.EXCEL2007.maxTextLength
        const val MAX_ARCHIVE_ENTRIES = 2048
        const val MAX_EXPANDED_BYTES = 64L * 1024 * 1024
        val dateColumns = setOf(Column.RECRUITMENT_START, Column.RECRUITMENT_END, Column.START_DATE, Column.END_DATE)
    }
}

internal data class UploadedExcelRow(
    val row: ActivityExcelRow,
    val errors: List<ActivityExcelRowError>,
)
