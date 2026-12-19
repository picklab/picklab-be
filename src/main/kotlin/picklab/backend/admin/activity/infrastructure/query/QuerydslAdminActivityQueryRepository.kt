package picklab.backend.admin.activity.infrastructure.query

import com.querydsl.core.BooleanBuilder
import com.querydsl.core.types.dsl.CaseBuilder
import com.querydsl.jpa.impl.JPAQueryFactory
import org.springframework.data.domain.Page
import org.springframework.data.domain.PageImpl
import org.springframework.data.domain.Pageable
import org.springframework.stereotype.Repository
import picklab.backend.activity.domain.entity.Activity
import picklab.backend.activity.domain.entity.QActivity.Companion.activity
import picklab.backend.activity.domain.enums.ActivityType
import picklab.backend.activity.domain.enums.RecruitmentEndType
import picklab.backend.activity.domain.enums.RecruitmentStatus
import picklab.backend.admin.activity.application.query.AdminActivityFilter
import picklab.backend.admin.activity.application.query.AdminActivityQueryRepository
import picklab.backend.admin.activity.application.query.AdminActivitySearchBy
import picklab.backend.admin.activity.application.query.AdminActivitySort
import picklab.backend.admin.activity.application.query.AdminActivitySummary
import picklab.backend.admin.activity.application.query.AdminRecruitmentStatus
import java.time.LocalDate

@Repository
class QuerydslAdminActivityQueryRepository(
    private val queryFactory: JPAQueryFactory,
) : AdminActivityQueryRepository {
    override fun findActivities(
        filter: AdminActivityFilter,
        pageable: Pageable,
        today: LocalDate,
    ): Page<AdminActivitySummary> {
        val status =
            CaseBuilder()
                .`when`(activity.recruitmentStartDate.gt(today))
                .then(AdminRecruitmentStatus.UPCOMING.name)
                .`when`(
                    activity.recruitmentEndType
                        .eq(RecruitmentEndType.FIXED)
                        .and(activity.recruitmentEndDate.lt(today))
                        .or(
                            activity.recruitmentEndType
                                .eq(
                                    RecruitmentEndType.CLOSE_ON_HIRE,
                                ).and(activity.status.eq(RecruitmentStatus.CLOSED)),
                        ),
                ).then(AdminRecruitmentStatus.CLOSED.name)
                .otherwise(AdminRecruitmentStatus.OPEN.name)
        val conditions = BooleanBuilder()
        filter.type?.let { conditions.and(activity.activityType.eq(it.discriminator)) }
        filter.visible?.let { conditions.and(activity.visible.eq(it)) }
        filter.status?.let { conditions.and(status.eq(it.name)) }
        filter.from?.let { conditions.and(activity.createdAt.goe(it.atStartOfDay())) }
        filter.to?.let { conditions.and(activity.createdAt.lt(it.plusDays(1).atStartOfDay())) }
        filter.keyword?.trim()?.takeIf { it.isNotEmpty() }?.let { keyword ->
            conditions.and(
                when (filter.searchBy) {
                    AdminActivitySearchBy.TITLE -> activity.title.containsIgnoreCase(keyword)
                    AdminActivitySearchBy.ORGANIZER -> activity.organizer.containsIgnoreCase(keyword)
                },
            )
        }

        val order =
            when (filter.sort) {
                AdminActivitySort.NEWEST -> activity.createdAt.desc()
                AdminActivitySort.DEADLINE -> activity.recruitmentEndDate.asc().nullsLast()
                AdminActivitySort.MOST_VIEWED -> activity.viewCount.desc()
            }
        val rows =
            queryFactory
                .select(activity, status)
                .from(activity)
                .where(conditions)
                .orderBy(order, activity.id.desc())
                .offset(pageable.offset)
                .limit(pageable.pageSize.toLong())
                .fetch()
                .map { it.get(activity)!!.toSummary(AdminRecruitmentStatus.valueOf(it.get(status)!!)) }
        val count =
            queryFactory
                .select(activity.count())
                .from(activity)
                .where(conditions)
                .fetchOne() ?: 0L
        return PageImpl(rows, pageable, count)
    }

    private fun Activity.toSummary(status: AdminRecruitmentStatus) =
        AdminActivitySummary(
            id = id,
            type = ActivityType.findByType(checkNotNull(activityType)),
            title = title,
            organizer = organizer,
            recruitmentStartDate = recruitmentStartDate,
            recruitmentEndDate = recruitmentEndDate,
            status = status,
            viewCount = viewCount,
            createdAt = createdAt,
            visible = visible,
        )
}
