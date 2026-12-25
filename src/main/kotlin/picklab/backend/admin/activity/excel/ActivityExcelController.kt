package picklab.backend.admin.activity.excel

import io.swagger.v3.oas.annotations.Operation
import io.swagger.v3.oas.annotations.media.Content
import io.swagger.v3.oas.annotations.media.Schema
import io.swagger.v3.oas.annotations.responses.ApiResponse
import io.swagger.v3.oas.annotations.tags.Tag
import jakarta.validation.Valid
import org.springframework.http.CacheControl
import org.springframework.http.ContentDisposition
import org.springframework.http.HttpHeaders
import org.springframework.http.MediaType
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.ExceptionHandler
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestPart
import org.springframework.web.bind.annotation.RestController
import org.springframework.web.multipart.MultipartFile
import picklab.backend.common.model.ErrorCode
import picklab.backend.common.model.ErrorResponseWrapper
import picklab.backend.common.model.ResponseWrapper
import picklab.backend.common.model.SuccessCode

@Tag(name = "공고")
@RestController
@RequestMapping("/v1/admin/activities/excel")
internal class ActivityExcelController(
    private val excel: ActivityExcelService,
) {
    @Operation(summary = "공고 일괄 등록 양식 다운로드")
    @GetMapping("/template", produces = [XLSX_MEDIA_TYPE])
    fun template(): ResponseEntity<ByteArray> = xlsxDownload("picklab-activity-template.xlsx", excel.template())

    @Operation(summary = "공고 엑셀 업로드 검증", description = ".xlsx 파일을 검증합니다. 최대 10MB, 300건이며 공고는 저장하지 않습니다.")
    @PostMapping("/validate", consumes = [MediaType.MULTIPART_FORM_DATA_VALUE])
    fun validate(
        @RequestPart("file") file: MultipartFile,
    ): ResponseWrapper<ActivityExcelValidation> = ResponseWrapper.success(SuccessCode.ADMIN_ACTIVITY_EXCEL_VALIDATED, excel.validate(file))

    @Operation(summary = "수정한 공고 엑셀 행 재검증")
    @PostMapping("/validate-row")
    fun validateRow(
        @Valid @RequestBody row: ActivityExcelRow,
    ): ResponseWrapper<ActivityExcelRowResult> = ResponseWrapper.success(SuccessCode.ADMIN_ACTIVITY_EXCEL_VALIDATED, excel.validateRow(row))

    @Operation(
        summary = "공고 엑셀 오류 내역 다운로드",
        description = "화면 필터나 페이지와 관계없이 모든 시트의 정상·오류 행을 보냅니다. 수정한 행은 최신 row와 errors를 사용합니다.",
    )
    @PostMapping("/errors", consumes = [MediaType.APPLICATION_JSON_VALUE], produces = [XLSX_MEDIA_TYPE])
    fun errors(
        @Valid @RequestBody request: ActivityExcelReportRequest,
    ): ResponseEntity<ByteArray> = xlsxDownload("picklab-activity-errors.xlsx", excel.errorReport(request))

    @Operation(summary = "검증된 공고 엑셀 행 일괄 등록", description = "등록할 행만 보내 주세요. 서버에서 다시 검증하고 한 번에 저장합니다.")
    @ApiResponse(responseCode = "200", description = "일괄 등록 완료", useReturnTypeSchema = true)
    @ApiResponse(responseCode = "400", content = [Content(schema = Schema(implementation = ErrorResponseWrapper::class))])
    @PostMapping("/register")
    fun register(
        @Valid @RequestBody request: ActivityExcelRows,
    ): ResponseWrapper<ActivityExcelRegistration> =
        ResponseWrapper.success(SuccessCode.ADMIN_ACTIVITY_EXCEL_REGISTERED, excel.register(request))

    @ExceptionHandler(ActivityExcelRegistrationException::class)
    fun handleRegistrationErrors(exception: ActivityExcelRegistrationException): ResponseEntity<ErrorResponseWrapper> {
        val code = ErrorCode.INVALID_INPUT_VALUE
        return ResponseEntity.status(code.status).body(ErrorResponseWrapper.error(code, code.message, exception.errors))
    }

    private fun xlsxDownload(
        fileName: String,
        bytes: ByteArray,
    ): ResponseEntity<ByteArray> =
        ResponseEntity
            .ok()
            .contentType(MediaType.parseMediaType(XLSX_MEDIA_TYPE))
            .cacheControl(CacheControl.noStore())
            .header(
                HttpHeaders.CONTENT_DISPOSITION,
                ContentDisposition
                    .attachment()
                    .filename(fileName)
                    .build()
                    .toString(),
            ).body(bytes)

    private companion object {
        const val XLSX_MEDIA_TYPE = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
    }
}
