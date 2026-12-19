package picklab.backend.review.domain.entity

import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.EnumType
import jakarta.persistence.Enumerated
import jakarta.persistence.FetchType
import jakarta.persistence.JoinColumn
import jakarta.persistence.ManyToOne
import jakarta.persistence.Table
import jakarta.persistence.Version
import org.hibernate.annotations.Comment
import org.hibernate.annotations.SQLDelete
import org.hibernate.annotations.SQLRestriction
import picklab.backend.activity.domain.entity.Activity
import picklab.backend.activity.domain.entity.RecordedActivity
import picklab.backend.common.model.SoftDeleteEntity
import picklab.backend.job.domain.entity.JobCategory
import picklab.backend.member.domain.entity.Member
import picklab.backend.review.domain.enums.ReviewApprovalStatus
import picklab.backend.review.domain.enums.ReviewRejectionReason

@Entity
@Table(name = "review")
@SQLDelete(sql = "UPDATE review SET deleted_at = NOW() WHERE id = ? AND revision = ?")
@SQLRestriction("deleted_at IS NULL")
class Review(
    @Column(name = "overall_score", nullable = false)
    @Comment("총 평점")
    var overallScore: Int,
    @Column(name = "info_score", nullable = false)
    @Comment("정보 점수")
    var infoScore: Int,
    @Column(name = "difficulty_score", nullable = false)
    @Comment("강도 점수")
    var difficultyScore: Int,
    @Column(name = "benefit_score", nullable = false)
    @Comment("혜택 점수")
    var benefitScore: Int,
    @Column(name = "summary", nullable = false)
    @Comment("한줄 평")
    var summary: String,
    @Column(name = "strength", length = 1000, nullable = false)
    @Comment("장점")
    var strength: String,
    @Column(name = "weakness", length = 1000, nullable = false)
    @Comment("단점")
    var weakness: String,
    @Column(name = "tips", length = 1000)
    @Comment("꿀팁")
    var tips: String? = null,
    @Column(name = "job_relevance_score", nullable = false)
    @Comment("직무 연관성 점수")
    var jobRelevanceScore: Int,
    @Column(name = "object_key")
    @Comment("인증 자료 객체 키")
    var objectKey: String? = null,
    @Column(name = "approval_status")
    @Enumerated(EnumType.STRING)
    @Comment("승인 여부 상태(미승인 / 승인 / 승인 중)")
    var reviewApprovalStatus: ReviewApprovalStatus,
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "member_id", nullable = false)
    val member: Member,
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "activity_id", nullable = false)
    val activity: Activity,
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "job_category_id", nullable = false)
    var jobCategory: JobCategory,
) : SoftDeleteEntity() {
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "activity_id", insertable = false, updatable = false)
    var recordedActivity: RecordedActivity? = null
        protected set

    fun referencedActivityId(): Long = recordedActivity?.id ?: activity.id

    @Version
    @Column(nullable = false)
    var revision: Long = 0
        protected set

    @Enumerated(EnumType.STRING)
    @Column(length = 50)
    var rejectionReason: ReviewRejectionReason? = null
        protected set

    @Column(length = 1000)
    var rejectionDetail: String? = null
        protected set

    fun recordDecision(
        status: ReviewApprovalStatus,
        reason: ReviewRejectionReason?,
        detail: String?,
    ) {
        reviewApprovalStatus = status
        rejectionReason = reason
        rejectionDetail = detail
    }

    fun update(
        overallScore: Int,
        infoScore: Int,
        difficultyScore: Int,
        benefitScore: Int,
        summary: String,
        strength: String,
        weakness: String,
        tips: String?,
        jobRelevanceScore: Int,
        objectKey: String?,
        approvalStatus: ReviewApprovalStatus,
        jobCategory: JobCategory,
    ) {
        this.overallScore = overallScore
        this.infoScore = infoScore
        this.difficultyScore = difficultyScore
        this.benefitScore = benefitScore
        this.summary = summary
        this.strength = strength
        this.weakness = weakness
        this.tips = tips
        this.jobRelevanceScore = jobRelevanceScore
        this.objectKey = objectKey
        if (approvalStatus != ReviewApprovalStatus.REJECTED || objectKey == null) {
            recordDecision(approvalStatus, null, null)
        } else {
            this.reviewApprovalStatus = approvalStatus
        }
        this.jobCategory = jobCategory
    }
}
