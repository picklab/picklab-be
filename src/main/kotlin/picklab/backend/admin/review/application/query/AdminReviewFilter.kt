package picklab.backend.admin.review.application.query

import jakarta.validation.constraints.AssertTrue
import jakarta.validation.constraints.Max
import jakarta.validation.constraints.Min
import jakarta.validation.constraints.Size
import org.springframework.format.annotation.DateTimeFormat
import picklab.backend.activity.domain.enums.ActivityType
import picklab.backend.review.domain.enums.ReviewApprovalStatus
import java.time.LocalDate

data class AdminReviewFilter(
    val status: ReviewApprovalStatus? = null,
    val type: ActivityType? = null,
    @field:DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    val from: LocalDate? = null,
    @field:DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    val to: LocalDate? = null,
    val searchBy: AdminReviewSearchBy = AdminReviewSearchBy.ACTIVITY,
    @field:Size(max = 100)
    val keyword: String? = null,
    val oldestFirst: Boolean = false,
    @field:Min(1)
    val page: Int = 1,
    @field:Min(1)
    @field:Max(100)
    val size: Int = 20,
) {
    @AssertTrue
    fun isDateRangeValid(): Boolean = from == null || to == null || from <= to
}

enum class AdminReviewSearchBy { ACTIVITY, AUTHOR }
