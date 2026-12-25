package picklab.backend.admin.activity.excel

import picklab.backend.activity.domain.enums.ActivityFieldType
import picklab.backend.activity.domain.enums.ActivityType
import picklab.backend.activity.domain.enums.DomainType
import picklab.backend.activity.domain.enums.EducationCostType
import picklab.backend.activity.domain.enums.EducationFormatType
import picklab.backend.activity.domain.enums.LocationType
import picklab.backend.activity.domain.enums.OrganizerType
import picklab.backend.activity.domain.enums.ParticipantType
import picklab.backend.job.domain.enums.JobGroup
import java.time.format.DateTimeFormatter
import java.time.format.ResolverStyle

internal const val MAX_EXCEL_ROWS = 300
internal const val MAX_EXCEL_BYTES = 10L * 1024 * 1024
internal const val GUIDE_SHEET_NAME = "작성 가이드"
internal const val FIRST_DATA_ROW_NUMBER = 3L
internal const val EXCEL_LAST_ROW_NUMBER = 1_048_576L
internal val excelDateFormat = DateTimeFormatter.ofPattern("uuuu.MM.dd").withResolverStyle(ResolverStyle.STRICT)

enum class ActivityExcelColumn(
    val header: String,
    internal val sample: String,
) {
    TITLE("활동명", "OO 서포터즈 모집"),
    ORGANIZER("주최기관/단체명", "OO전자"),
    ORGANIZER_TYPE("주최기관 유형", "대기업"),
    AUDIENCES("참여대상", "대학생, 직장인/일반인"),
    RECRUITMENT_START("모집 시작일", "2027.01.01"),
    RECRUITMENT_END("모집 마감일", "2027.01.20"),
    START_DATE("활동 시작일", "2027.02.01"),
    END_DATE("활동 종료일", "2027.06.30"),
    JOB_TAGS("관련직무 태그", "기획, 마케팅"),
    APPLICATION_URL("지원하기 링크", "https://apply.example.com"),
    HOMEPAGE_URL("홈페이지 링크", "https://example.com"),
    DESCRIPTION("상세 내용", "활동 내용 및 모집 일정"),
    VISIBLE("노출 여부", "N"),
    ACTIVITY_FIELD("활동분야", "서포터즈"),
    LOCATIONS("모임지역", "서울/인천"),
    SEMINAR_TIME("강연 일시", "2027.03.12 19:00~21:00"),
    SEMINAR_VENUE("강연 장소", "OO센터"),
    EDUCATION_FORMAT("참여방식", "온/오프라인 혼합"),
    EDUCATION_COST_TYPE("비용", "일부 국비지원"),
    EDUCATION_COST("비용 금액", "300000"),
    DOMAINS("공모 분야", "웹 (Web), AI"),
    AWARD_AMOUNT("시상규모", "7500000"),
    FIRST_PRIZE("1등 상금", "3000000"),
}

internal enum class ActivityExcelSheet(
    val type: ActivityType,
    val sheetName: String,
    private val sampleTitle: String,
    vararg details: ActivityExcelColumn,
) {
    EXTRACURRICULAR(
        ActivityType.EXTRACURRICULAR,
        "대외활동",
        "OO 서포터즈 모집",
        ActivityExcelColumn.ACTIVITY_FIELD,
        ActivityExcelColumn.LOCATIONS,
    ),
    SEMINAR(
        ActivityType.SEMINAR,
        "강연·세미나",
        "서비스 기획 실무 세미나",
        ActivityExcelColumn.LOCATIONS,
        ActivityExcelColumn.SEMINAR_TIME,
        ActivityExcelColumn.SEMINAR_VENUE,
    ),
    EDUCATION(
        ActivityType.EDUCATION,
        "교육",
        "디지털 마케팅 실무 과정",
        ActivityExcelColumn.EDUCATION_FORMAT,
        ActivityExcelColumn.EDUCATION_COST_TYPE,
        ActivityExcelColumn.EDUCATION_COST,
        ActivityExcelColumn.LOCATIONS,
    ),
    COMPETITION(
        ActivityType.COMPETITION,
        "공모전·해커톤",
        "AI 웹서비스 아이디어 공모전",
        ActivityExcelColumn.DOMAINS,
        ActivityExcelColumn.AWARD_AMOUNT,
        ActivityExcelColumn.FIRST_PRIZE,
    ),
    ;

    val columns = commonColumns + details

    fun sampleValue(column: ActivityExcelColumn): String = if (column == ActivityExcelColumn.TITLE) sampleTitle else column.sample

    companion object {
        fun forType(type: ActivityType): ActivityExcelSheet = entries.first { it.type == type }
    }
}

private val commonColumns =
    listOf(
        ActivityExcelColumn.TITLE,
        ActivityExcelColumn.ORGANIZER,
        ActivityExcelColumn.ORGANIZER_TYPE,
        ActivityExcelColumn.AUDIENCES,
        ActivityExcelColumn.RECRUITMENT_START,
        ActivityExcelColumn.RECRUITMENT_END,
        ActivityExcelColumn.START_DATE,
        ActivityExcelColumn.END_DATE,
        ActivityExcelColumn.JOB_TAGS,
        ActivityExcelColumn.APPLICATION_URL,
        ActivityExcelColumn.HOMEPAGE_URL,
        ActivityExcelColumn.DESCRIPTION,
        ActivityExcelColumn.VISIBLE,
    )

internal object ActivityExcelOptions {
    val organizerTypes = OrganizerType.entries.associateBy { it.label }
    val audiences = ParticipantType.entries.associateBy { it.label }
    val jobGroups = JobGroup.entries.associateBy { it.label }
    val visibility = mapOf("Y" to true, "N" to false)
    val activityFields =
        listOf(
            ActivityFieldType.SUPPORTERS,
            ActivityFieldType.MARKETER,
            ActivityFieldType.MENTORING,
            ActivityFieldType.PRESS,
            ActivityFieldType.OVERSEAS_VOLUNTEER,
            ActivityFieldType.DOMESTIC_VOLUNTEER,
        ).associateBy { it.label }
    val locations = LocationType.entries.associateBy { it.label }
    val educationFormats =
        mapOf(
            "온라인" to EducationFormatType.ONLINE,
            "오프라인" to EducationFormatType.OFFLINE,
            "온/오프라인 혼합" to EducationFormatType.ALL,
        )
    val educationCosts = EducationCostType.entries.associateBy { it.label }

    val domains =
        DomainType.entries.associateBy {
            when (it) {
                DomainType.WEB -> "웹 (Web)"
                DomainType.MOBILE -> "모바일 (App)"
                else -> it.label
            }
        }
    val dropdowns =
        mapOf(
            ActivityExcelColumn.ORGANIZER_TYPE to organizerTypes.keys,
            ActivityExcelColumn.VISIBLE to visibility.keys,
            ActivityExcelColumn.ACTIVITY_FIELD to activityFields.keys,
            ActivityExcelColumn.EDUCATION_FORMAT to educationFormats.keys,
            ActivityExcelColumn.EDUCATION_COST_TYPE to educationCosts.keys,
        )
}
