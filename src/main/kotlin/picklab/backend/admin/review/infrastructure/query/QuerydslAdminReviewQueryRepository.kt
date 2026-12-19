package picklab.backend.admin.review.infrastructure.query

import com.querydsl.core.BooleanBuilder
import com.querydsl.jpa.impl.JPAQueryFactory
import org.springframework.data.domain.PageImpl
import org.springframework.data.domain.Pageable
import org.springframework.stereotype.Repository
import picklab.backend.activity.domain.entity.QRecordedActivity.Companion.recordedActivity
import picklab.backend.activity.domain.enums.ActivityType
import picklab.backend.admin.review.application.query.AdminReviewDetail
import picklab.backend.admin.review.application.query.AdminReviewFilter
import picklab.backend.admin.review.application.query.AdminReviewPage
import picklab.backend.admin.review.application.query.AdminReviewQueryRepository
import picklab.backend.admin.review.application.query.AdminReviewSearchBy
import picklab.backend.admin.review.application.query.AdminReviewSummary
import picklab.backend.common.model.toPageResponse
import picklab.backend.member.domain.entity.QMember.Companion.member
import picklab.backend.review.domain.entity.QReview.Companion.review
import picklab.backend.review.domain.entity.Review
import picklab.backend.review.domain.enums.ReviewApprovalStatus

@Repository
class QuerydslAdminReviewQueryRepository(
    private val queryFactory: JPAQueryFactory,
) : AdminReviewQueryRepository {
    override fun findReviews(
        filter: AdminReviewFilter,
        pageable: Pageable,
    ): AdminReviewPage {
        val conditions = BooleanBuilder(review.objectKey.isNotNull.and(review.objectKey.ne("")))
        filter.type?.let { conditions.and(recordedActivity.activityType.eq(it.discriminator)) }
        filter.from?.let { conditions.and(review.createdAt.goe(it.atStartOfDay())) }
        filter.to?.let { conditions.and(review.createdAt.lt(it.plusDays(1).atStartOfDay())) }
        filter.keyword?.trim()?.takeIf { it.isNotEmpty() }?.let { keyword ->
            conditions.and(
                when (filter.searchBy) {
                    AdminReviewSearchBy.ACTIVITY -> recordedActivity.title.containsIgnoreCase(keyword)
                    AdminReviewSearchBy.AUTHOR -> member.nickname.containsIgnoreCase(keyword)
                },
            )
        }

        val statusCounts =
            queryFactory
                .select(review.reviewApprovalStatus, review.count())
                .from(review)
                .join(review.recordedActivity, recordedActivity)
                .leftJoin(review.member, member)
                .where(conditions)
                .groupBy(review.reviewApprovalStatus)
                .fetch()
                .associate { it.get(review.reviewApprovalStatus)!! to (it.get(review.count()) ?: 0L) }
        val counts = ReviewApprovalStatus.entries.associateWith { statusCounts[it] ?: 0L }

        val order = if (filter.oldestFirst) review.createdAt.asc() else review.createdAt.desc()
        val rows =
            queryFactory
                .select(review, recordedActivity.title, recordedActivity.activityType, member.nickname)
                .from(review)
                .join(review.recordedActivity, recordedActivity)
                .leftJoin(review.member, member)
                .where(conditions, filter.status?.let { review.reviewApprovalStatus.eq(it) })
                .orderBy(order, review.id.desc())
                .offset(pageable.offset)
                .limit(pageable.pageSize.toLong())
                .fetch()
                .map {
                    it.get(review)!!.toSummary(
                        it.get(recordedActivity.title)!!,
                        it.get(recordedActivity.activityType)!!,
                        it.get(member.nickname),
                    )
                }
        val total = filter.status?.let { counts.getValue(it) } ?: counts.values.sum()

        return AdminReviewPage(PageImpl(rows, pageable, total).toPageResponse(), counts)
    }

    override fun findDetail(id: Long): AdminReviewDetail? {
        val row =
            queryFactory
                .select(review, recordedActivity.title, recordedActivity.activityType, recordedActivity.organizer, member.nickname)
                .from(review)
                .join(review.recordedActivity, recordedActivity)
                .leftJoin(review.member, member)
                .where(review.id.eq(id), review.objectKey.isNotNull, review.objectKey.ne(""))
                .fetchOne() ?: return null
        val target = row.get(review)!!
        return AdminReviewDetail(
            review =
                target.toSummary(
                    row.get(recordedActivity.title)!!,
                    row.get(recordedActivity.activityType)!!,
                    row.get(member.nickname),
                ),
            organization = row.get(recordedActivity.organizer),
            infoScore = target.infoScore,
            difficultyScore = target.difficultyScore,
            benefitScore = target.benefitScore,
            strength = target.strength,
            weakness = target.weakness,
            tips = target.tips,
            jobRelevanceScore = target.jobRelevanceScore,
            revision = target.revision,
            rejectionReason = target.rejectionReason,
            rejectionDetail = target.rejectionDetail,
        )
    }

    override fun findEvidenceKey(id: Long): String? =
        queryFactory
            .select(review.objectKey)
            .from(review)
            .where(review.id.eq(id), review.objectKey.isNotNull, review.objectKey.ne(""))
            .fetchOne()

    private fun Review.toSummary(
        title: String,
        type: String,
        nickname: String?,
    ) = AdminReviewSummary(
        id = id,
        activityType = ActivityType.findByType(type),
        activityTitle = title,
        author = nickname?.let { it.take((it.length - 1).coerceIn(0, 4)) + "***" } ?: "탈퇴한 회원",
        overallScore = overallScore,
        summary = summary,
        createdAt = createdAt,
        status = reviewApprovalStatus,
    )
}
