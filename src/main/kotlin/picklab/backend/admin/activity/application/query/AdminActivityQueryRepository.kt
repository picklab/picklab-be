package picklab.backend.admin.activity.application.query

import org.springframework.data.domain.Page
import org.springframework.data.domain.Pageable
import java.time.LocalDate

interface AdminActivityQueryRepository {
    fun findActivities(
        filter: AdminActivityFilter,
        pageable: Pageable,
        today: LocalDate,
    ): Page<AdminActivitySummary>
}
