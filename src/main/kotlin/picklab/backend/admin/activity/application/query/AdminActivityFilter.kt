package picklab.backend.admin.activity.application.query

import jakarta.validation.constraints.AssertTrue
import jakarta.validation.constraints.Max
import jakarta.validation.constraints.Min
import jakarta.validation.constraints.Size
import org.springframework.format.annotation.DateTimeFormat
import picklab.backend.activity.domain.enums.ActivityType
import java.time.LocalDate

data class AdminActivityFilter(
    val type: ActivityType? = null,
    val visible: Boolean? = null,
    val status: AdminRecruitmentStatus? = null,
    @field:DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    val from: LocalDate? = null,
    @field:DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    val to: LocalDate? = null,
    val searchBy: AdminActivitySearchBy = AdminActivitySearchBy.TITLE,
    @field:Size(max = 100)
    val keyword: String? = null,
    val sort: AdminActivitySort = AdminActivitySort.NEWEST,
    @field:Min(1)
    val page: Int = 1,
    @field:Min(1)
    @field:Max(100)
    val size: Int = 20,
) {
    @AssertTrue
    fun isDateRangeValid(): Boolean = from == null || to == null || from <= to
}

enum class AdminActivitySort {
    NEWEST,
    DEADLINE,
    MOST_VIEWED,
}

enum class AdminActivitySearchBy {
    TITLE,
    ORGANIZER,
}

enum class AdminRecruitmentStatus {
    UPCOMING,
    OPEN,
    CLOSED,
}
