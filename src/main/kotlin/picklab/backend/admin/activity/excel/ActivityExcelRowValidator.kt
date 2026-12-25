package picklab.backend.admin.activity.excel

import org.springframework.stereotype.Component
import org.springframework.web.util.HtmlUtils
import picklab.backend.activity.domain.enums.ActivityType
import picklab.backend.activity.domain.enums.EducationCostType
import picklab.backend.activity.domain.enums.EducationFormatType
import picklab.backend.activity.domain.enums.RecruitmentEndType
import picklab.backend.activity.entrypoint.request.ActivityJobCategoryRequest
import picklab.backend.admin.activity.AdminActivityForm
import picklab.backend.admin.activity.isWebUrl
import picklab.backend.job.domain.enums.JobGroup
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.format.ResolverStyle
import picklab.backend.admin.activity.excel.ActivityExcelColumn as Column

@Component
internal class ActivityExcelRowValidator {
    fun validate(
        row: ActivityExcelRow,
        registeredJobGroups: Set<JobGroup>,
        cellErrors: List<ActivityExcelRowError> = emptyList(),
    ): ActivityExcelRowResult {
        val layout = ActivityExcelSheet.forType(row.type)
        val input = RowInput(row.values, cellErrors)
        (row.values.keys - layout.columns.toSet()).forEach { input.error(it, "이 공고 유형의 입력 항목이 아닙니다.") }

        val title = input.text(Column.TITLE, required = true, maxLength = 50)
        val organizer = input.text(Column.ORGANIZER, required = true, maxLength = 100)
        val organizerType = input.choice(Column.ORGANIZER_TYPE, ActivityExcelOptions.organizerTypes)
        val audiences = input.choices(Column.AUDIENCES, ActivityExcelOptions.audiences)
        val recruitmentStart = input.date(Column.RECRUITMENT_START)
        val recruitmentEndType =
            if (input.text(Column.RECRUITMENT_END) == RecruitmentEndType.ALWAYS_OPEN.label) {
                RecruitmentEndType.ALWAYS_OPEN
            } else {
                RecruitmentEndType.FIXED
            }
        val recruitmentEnd =
            if (recruitmentEndType == RecruitmentEndType.FIXED) {
                input.date(Column.RECRUITMENT_END, "모집 마감일에 YYYY.MM.DD 형식의 날짜 또는 상시모집을 입력해 주세요.")
            } else {
                null
            }
        val startDate = input.date(Column.START_DATE)
        val endDate = input.date(Column.END_DATE)
        if (recruitmentStart != null && recruitmentEnd != null && recruitmentEnd < recruitmentStart) {
            input.error(Column.RECRUITMENT_END, "모집 마감일은 모집 시작일 이후여야 합니다.")
        }
        if (startDate != null && endDate != null && endDate < startDate) {
            input.error(Column.END_DATE, "활동 종료일은 활동 시작일 이후여야 합니다.")
        }
        val jobGroups = input.choices(Column.JOB_TAGS, ActivityExcelOptions.jobGroups)
        val missingJobGroups = jobGroups - registeredJobGroups
        if (missingJobGroups.isNotEmpty()) {
            val labels = missingJobGroups.joinToString(", ") { it.label }
            input.error(Column.JOB_TAGS, "등록되지 않은 직무 태그입니다: $labels")
        }
        val jobCategories = jobGroups.map { ActivityJobCategoryRequest(it) }
        val applicationUrl = input.url(Column.APPLICATION_URL, required = true)
        val homepageUrl = input.url(Column.HOMEPAGE_URL, required = false)
        val description = input.text(Column.DESCRIPTION, maxLength = DESCRIPTION_MAX_LENGTH)
        val escapedDescription = description?.let { HtmlUtils.htmlEscape(it, "UTF-8") }
        if (escapedDescription != null && escapedDescription.length > DESCRIPTION_MAX_LENGTH) {
            input.error(Column.DESCRIPTION, "특수문자를 포함한 상세 내용의 저장 길이가 2,000자를 초과했습니다.")
        }
        val visible = input.choice(Column.VISIBLE, ActivityExcelOptions.visibility, required = false) ?: false

        val educationFormat =
            if (row.type == ActivityType.EDUCATION) input.choice(Column.EDUCATION_FORMAT, ActivityExcelOptions.educationFormats) else null
        val costType =
            if (row.type == ActivityType.EDUCATION) input.choice(Column.EDUCATION_COST_TYPE, ActivityExcelOptions.educationCosts) else null
        val locations =
            when {
                row.type == ActivityType.COMPETITION -> emptyList()
                educationFormat == EducationFormatType.ONLINE -> {
                    if (input.text(Column.LOCATIONS) != null) input.error(Column.LOCATIONS, "온라인 교육의 모임지역은 비워 주세요.")
                    emptyList()
                }
                else -> input.choices(Column.LOCATIONS, ActivityExcelOptions.locations)
            }
        val activityField =
            if (row.type == ActivityType.EXTRACURRICULAR) input.choice(Column.ACTIVITY_FIELD, ActivityExcelOptions.activityFields) else null
        val seminarTime = if (row.type == ActivityType.SEMINAR) input.seminarTime() else null
        val seminarVenue = if (row.type == ActivityType.SEMINAR) input.text(Column.SEMINAR_VENUE, maxLength = 255) else null
        val domains = if (row.type == ActivityType.COMPETITION) input.choices(Column.DOMAINS, ActivityExcelOptions.domains) else emptyList()
        val cost =
            when (row.type) {
                ActivityType.EDUCATION -> input.amount(Column.EDUCATION_COST, required = costType in paidEducationCosts)
                ActivityType.COMPETITION -> input.amount(Column.AWARD_AMOUNT, required = true)
                else -> null
            }
        val firstPrize = if (row.type == ActivityType.COMPETITION) input.amount(Column.FIRST_PRIZE) else null

        val form =
            if (input.errors.isEmpty()) {
                AdminActivityForm(
                    type = row.type,
                    title = checkNotNull(title),
                    organizer = organizer,
                    organizerType = checkNotNull(organizerType),
                    audiences = audiences,
                    locations = locations,
                    domains = domains,
                    recruitmentStartDate = checkNotNull(recruitmentStart),
                    recruitmentEndDate = recruitmentEnd,
                    recruitmentEndType = recruitmentEndType,
                    startDate = checkNotNull(startDate),
                    endDate = endDate,
                    homepageUrl = homepageUrl,
                    applicationUrl = applicationUrl,
                    description = escapedDescription,
                    jobCategories = jobCategories,
                    visible = visible,
                    activityField = activityField,
                    seminarStartsAt = seminarTime?.first,
                    seminarEndsAt = seminarTime?.second,
                    seminarVenue = seminarVenue,
                    educationFormat = educationFormat,
                    costType = costType,
                    cost = cost,
                    firstPrize = firstPrize,
                )
            } else {
                null
            }
        return ActivityExcelRowResult(row, layout.sheetName, form, input.errors)
    }

    private class RowInput(
        private val values: Map<Column, String>,
        cellErrors: List<ActivityExcelRowError>,
    ) {
        val errors = cellErrors.toMutableList()

        fun error(
            column: Column,
            message: String,
        ) {
            if (errors.none { it.column == column }) errors += ActivityExcelRowError(column, message)
        }

        fun text(
            column: Column,
            required: Boolean = false,
            maxLength: Int? = null,
        ): String? {
            val value = values[column]?.trim()?.takeIf { it.isNotEmpty() }
            if (required && value == null) error(column, "필수 항목입니다.")
            if (maxLength != null && value != null && value.length > maxLength) {
                error(column, "${maxLength}자 이내로 입력해 주세요.")
                return null
            }
            return value
        }

        fun <T : Any> choice(
            column: Column,
            options: Map<String, T>,
            required: Boolean = true,
        ): T? {
            val value = text(column, required) ?: return null
            return options[value] ?: run {
                error(column, "허용되는 선택값을 입력해 주세요.")
                null
            }
        }

        fun <T : Any> choices(
            column: Column,
            options: Map<String, T>,
        ): List<T> {
            val value = text(column, required = true) ?: return emptyList()
            val selected = value.split(',').map { options[it.trim()] }
            if (selected.any { it == null }) error(column, "허용되는 선택값을 쉼표로 구분해 입력해 주세요.")
            return selected.filterNotNull().distinct()
        }

        fun date(
            column: Column,
            invalidFormatMessage: String = "날짜를 YYYY.MM.DD 형식으로 입력해 주세요.",
        ): LocalDate? {
            val value = text(column, required = true) ?: return null
            return parseDate(value) ?: run {
                error(column, invalidFormatMessage)
                null
            }
        }

        fun url(
            column: Column,
            required: Boolean,
        ): String? {
            val value = text(column, required, maxLength = 255) ?: return null
            if (!isWebUrl(value)) error(column, "http:// 또는 https://로 시작하는 웹 주소를 입력해 주세요.")
            return value
        }

        fun amount(
            column: Column,
            required: Boolean = false,
        ): Long? {
            val value = text(column, required) ?: return null
            return value.toLongOrNull()?.takeIf { it >= 0 } ?: run {
                error(column, "0 이상의 금액을 숫자(원)로 입력해 주세요.")
                null
            }
        }

        fun seminarTime(): Pair<LocalDateTime, LocalDateTime>? {
            val value = text(Column.SEMINAR_TIME) ?: return null
            val match = seminarPattern.matchEntire(value)
            val date = match?.groupValues?.get(1)?.let(::parseDate)
            val start = match?.groupValues?.get(2)?.let { runCatching { LocalTime.parse(it, timeFormat) }.getOrNull() }
            val end = match?.groupValues?.get(3)?.let { runCatching { LocalTime.parse(it, timeFormat) }.getOrNull() }
            if (date == null || start == null || end == null) {
                error(Column.SEMINAR_TIME, "YYYY.MM.DD HH:MM~HH:MM 형식으로 입력해 주세요.")
                return null
            }
            if (end < start) {
                error(Column.SEMINAR_TIME, "종료 시간은 시작 시간 이후여야 합니다.")
                return null
            }
            return date.atTime(start) to date.atTime(end)
        }
    }

    private companion object {
        const val DESCRIPTION_MAX_LENGTH = 2000
        val paidEducationCosts = setOf(EducationCostType.PAID, EducationCostType.PARTIALLY_GOVERNMENT)
        val datePattern = Regex("""[0-9]{4}\.[0-9]{2}\.[0-9]{2}""")
        val seminarPattern = Regex("""([0-9]{4}\.[0-9]{2}\.[0-9]{2}) ([0-9]{2}:[0-9]{2})\s*~\s*([0-9]{2}:[0-9]{2})""")
        val timeFormat = DateTimeFormatter.ofPattern("HH:mm").withResolverStyle(ResolverStyle.STRICT)

        fun parseDate(value: String): LocalDate? =
            if (datePattern.matches(value)) {
                runCatching { LocalDate.parse(value, excelDateFormat) }.getOrNull()?.takeIf { it.year > 0 }
            } else {
                null
            }
    }
}
