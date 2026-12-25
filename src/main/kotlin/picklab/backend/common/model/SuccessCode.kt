package picklab.backend.common.model

import org.springframework.http.HttpStatus

enum class SuccessCode(
    val status: HttpStatus,
    val message: String,
) {
    SOCIAL_LOGIN_SUCCESS(HttpStatus.OK, "소셜 로그인에 성공했습니다."),
    JOB_DETAILS_RETRIEVED(HttpStatus.OK, "직무 상세 목록 조회에 성공했습니다."),
    UNIVERSITIES_RETRIEVED(HttpStatus.OK, "대학교 목록 조회에 성공했습니다."),
    HIGH_SCHOOLS_RETRIEVED(HttpStatus.OK, "고등학교 목록 조회에 성공했습니다."),
    SIGNUP_SUCCESS(HttpStatus.OK, "회원 가입에 성공했습니다."),
    ACCESS_TOKEN_REFRESHED(HttpStatus.OK, "액세스 토큰 재발급에 성공했습니다."),

    // Member 관련
    MEMBER_INFO_UPDATED(HttpStatus.OK, "회원 정보 수정에 성공했습니다."),
    MEMBER_JOB_CATEGORY_UPDATED(HttpStatus.OK, "관심 직무 수정에 성공했습니다."),
    MEMBER_PROFILE_IMAGE_UPDATED(HttpStatus.OK, "프로필 이미지 변경에 성공했습니다."),
    MEMBER_EMAIL_UPDATED(HttpStatus.OK, "이메일 변경에 성공했습니다."),
    SEND_EMAIL_CODE(HttpStatus.OK, "인증 코드를 발송했습니다."),
    VERIFY_EMAIL_CODE(HttpStatus.OK, "이메일 코드 인증에 성공했습니다."),
    UPDATE_EMAIL_AGREEMENT(HttpStatus.OK, "이메일 마케팅 수신 동의 정보를 수정했습니다."),
    GET_MEMBER_SOCIAL_LOGINS(HttpStatus.OK, "소셜 로그인 연동 정보 조회에 성공했습니다."),
    GET_MEMBER_ME(HttpStatus.OK, "내 정보 조회에 성공했습니다."),
    CHECK_NICKNAME_AVAILABILITY(HttpStatus.OK, "닉네임 사용 가능 여부 조회에 성공했습니다."),
    MEMBER_WITHDRAW(HttpStatus.OK, "회원 탈퇴에 성공했습니다."),
    SUBMIT_SURVEY(HttpStatus.OK, "탈퇴 설문 제출에 성공했습니다."),
    MEMBER_NOTIFICATION_UPDATED(HttpStatus.OK, "알림 변경에 성공했습니다."),

    // Activity 관련
    GET_ACTIVITIES(HttpStatus.OK, "활동 목록 조회에 성공했습니다."),
    GET_ACTIVITY_DETAIL(HttpStatus.OK, "활동 상세 조회에 성공했습니다."),
    CREATE_ACTIVITY(HttpStatus.OK, "활동 생성에 성공했습니다."),
    ADMIN_LOGIN(HttpStatus.OK, "관리자 로그인에 성공했습니다."),
    ADMIN_ACTIVITY_UPDATED(HttpStatus.OK, "공고를 수정했습니다."),
    ADMIN_ACTIVITY_DELETED(HttpStatus.OK, "공고를 삭제했습니다."),
    ADMIN_ACTIVITY_EXCEL_VALIDATED(HttpStatus.OK, "공고 엑셀 입력값을 검증했습니다."),
    ADMIN_ACTIVITY_EXCEL_REGISTERED(HttpStatus.OK, "공고를 일괄 등록했습니다."),
    CREATE_ACTIVITY_GROUP(HttpStatus.OK, "활동 그룹 생성에 성공했습니다."),
    GET_ACTIVITY_GROUPS(HttpStatus.OK, "활동 그룹 목록 조회에 성공했습니다."),
    ACTIVITY_BOOKMARK_CREATED(HttpStatus.CREATED, "북마크가 추가되었습니다."),
    ACTIVITY_BOOKMARK_REMOVED(HttpStatus.OK, "북마크가 삭제되었습니다."),
    GET_BOOKMARKS(HttpStatus.OK, "북마크 목록 조회에 성공했습니다."),
    INCREASE_VIEW_COUNT(HttpStatus.OK, "조회 수 증가에 성공했습니다."),

    // Activity Participation 관련
    CREATE_ACTIVITY_PARTICIPATION(HttpStatus.CREATED, "활동을 지원 완료로 표시했습니다."),
    DELETE_ACTIVITY_PARTICIPATION(HttpStatus.OK, "활동 지원 완료 표시를 취소했습니다."),
    UPDATE_ACTIVITY_PARTICIPATION(HttpStatus.OK, "활동 결과를 수정했습니다."),
    GET_ACTIVITY_PARTICIPATIONS(HttpStatus.OK, "활동 결과 목록 조회에 성공했습니다."),
    GET_ACTIVITY_PARTICIPATION_SUMMARY(HttpStatus.OK, "활동 결과 현황 조회에 성공했습니다."),

    // Archive 관련
    CREATE_ARCHIVE_SUCCESS(HttpStatus.OK, "아카이브 생성에 성공했습니다."),
    UPDATE_ARCHIVE_RECORD_SUCCESS(HttpStatus.OK, "아카이브 기록 내용 수정에 성공했습니다."),
    GET_ARCHIVE_LIST(HttpStatus.OK, "아카이브 목록 조회에 성공했습니다."),

    // Notification 관련
    SEND_NOTIFICATION_SUCCESS(HttpStatus.OK, "알림 전송에 성공했습니다."),
    GET_NOTIFICATIONS_SUCCESS(HttpStatus.OK, "알림 목록 조회에 성공했습니다."),
    GET_RECENT_NOTIFICATIONS_SUCCESS(HttpStatus.OK, "최근 알림 목록 조회에 성공했습니다."),
    MARK_NOTIFICATION_READ_SUCCESS(HttpStatus.OK, "알림 읽음 처리에 성공했습니다."),
    MARK_ALL_NOTIFICATIONS_READ_SUCCESS(HttpStatus.OK, "모든 알림 읽음 처리에 성공했습니다."),
    DELETE_NOTIFICATION_SUCCESS(HttpStatus.OK, "알림을 삭제했습니다."),
    DELETE_ALL_MEMBER_NOTIFICATION(HttpStatus.OK, "모든 알림을 삭제했습니다."),

    // Review 관련
    GET_REVIEW(HttpStatus.OK, "리뷰 단건 조회에 성공했습니다."),
    GET_REVIEWS(HttpStatus.OK, "리뷰 목록 조회에 성공했습니다."),
    CREATE_REVIEW_SUCCESS(HttpStatus.OK, "리뷰 생성에 성공했습니다."),
    UPDATE_REVIEW_SUCCESS(HttpStatus.OK, "리뷰 수정에 성공했습니다."),
    REVIEW_DECISION_SAVED(HttpStatus.OK, "리뷰 심사 결과를 저장했습니다."),
    DELETE_REVIEW_SUCCESS(HttpStatus.OK, "리뷰 삭제에 성공했습니다."),
    MARK_REVIEW_HELPFUL_SUCCESS(HttpStatus.OK, "리뷰에 도움돼요를 표시했습니다."),
    UNMARK_REVIEW_HELPFUL_SUCCESS(HttpStatus.OK, "리뷰 도움돼요를 취소했습니다."),
    GET_JOB_RELEVANCE_AVG_SCORES_SUCCESS(HttpStatus.OK, "직무 관련도 평균 점수 조회에 성공했습니다."),
    GET_SATISFACTION_AVG_SCORES_SUCCESS(HttpStatus.OK, "활동별 만족도 통계 조회에 성공했습니다."),

    // Search 관련
    SEARCH_SUCCESS(HttpStatus.OK, "검색에 성공했습니다."),
    SEARCH_ACTIVITIES_SUCCESS(HttpStatus.OK, "검색 결과 조회에 성공했습니다."),
    SEARCH_AUTOCOMPLETE_SUCCESS(HttpStatus.OK, "자동완성 검색에 성공했습니다."),
    SEARCH_HISTORY_CREATED(HttpStatus.CREATED, "검색 기록을 생성했습니다."),
    SEARCH_HISTORY_RETRIEVED(HttpStatus.OK, "검색 기록 조회에 성공했습니다."),
    RECENT_KEYWORDS_RETRIEVED(HttpStatus.OK, "최근 검색어 조회에 성공했습니다."),
    POPULAR_SEARCH_KEYWORDS_RETRIEVED(HttpStatus.OK, "인기 검색어 조회에 성공했습니다."),
    SEARCH_HISTORY_DELETED(HttpStatus.OK, "검색 기록을 삭제했습니다."),
    SEARCH_HISTORY_ALL_DELETED(HttpStatus.OK, "모든 검색 기록을 삭제했습니다."),

    // File Upload 관련
    GET_PRESIGNED_URL(HttpStatus.OK, "Presigned URL 발급에 성공했습니다."),
}
