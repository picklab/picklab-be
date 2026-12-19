package picklab.backend.admin

import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.beans.factory.annotation.Value
import org.springframework.http.HttpHeaders
import org.springframework.http.MediaType
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder
import org.springframework.test.context.TestPropertySource
import org.springframework.test.web.servlet.delete
import org.springframework.test.web.servlet.get
import org.springframework.test.web.servlet.patch
import org.springframework.test.web.servlet.post
import org.springframework.test.web.servlet.put
import picklab.backend.activity.domain.enums.ActivityFieldType
import picklab.backend.activity.domain.enums.ActivityType
import picklab.backend.activity.domain.enums.LocationType
import picklab.backend.activity.domain.enums.OrganizerType
import picklab.backend.activity.domain.enums.ParticipantType
import picklab.backend.activity.domain.repository.ActivityRepository
import picklab.backend.activity.entrypoint.request.ActivityUploadFileRequest
import picklab.backend.admin.activity.AdminActivityForm
import picklab.backend.admin.auth.AdminAccount
import picklab.backend.admin.auth.AdminAccountRepository
import picklab.backend.archive.domain.entity.Archive
import picklab.backend.archive.domain.enums.DetailRoleType
import picklab.backend.archive.domain.enums.RoleType
import picklab.backend.archive.domain.enums.WriteStatus
import picklab.backend.archive.domain.repository.ArchiveRepository
import picklab.backend.auth.infrastructure.AccessTokenProvider
import picklab.backend.member.domain.entity.Member
import picklab.backend.member.domain.repository.MemberRepository
import picklab.backend.participation.domain.entity.ActivityParticipation
import picklab.backend.participation.domain.enums.ApplicationStatus
import picklab.backend.participation.domain.enums.ProgressStatus
import picklab.backend.participation.domain.repository.ActivityParticipationRepository
import picklab.backend.template.IntegrationTest
import software.amazon.awssdk.core.sync.RequestBody
import software.amazon.awssdk.services.s3.S3Client
import software.amazon.awssdk.services.s3.model.BucketAlreadyOwnedByYouException
import java.time.LocalDate

@TestPropertySource(properties = ["jwt.access.expiration=60000"])
class AdminAuthenticationIntegrationTest : IntegrationTest() {
    @Autowired
    lateinit var adminAccounts: AdminAccountRepository

    @Autowired
    lateinit var tokens: AccessTokenProvider

    @Autowired
    lateinit var activities: ActivityRepository

    @Autowired
    lateinit var members: MemberRepository

    @Autowired
    lateinit var participations: ActivityParticipationRepository

    @Autowired
    lateinit var archives: ArchiveRepository

    @Autowired
    lateinit var s3: S3Client

    @Value("\${oci.storage.bucket-name}")
    lateinit var bucket: String

    @BeforeEach
    fun setUp() {
        cleanUp.all()
    }

    @Test
    fun `전용 계정은 로그인할 수 있고 비활성화하면 발급된 토큰도 거부된다`() {
        val admin = adminAccounts.save(AdminAccount(loginId = "operator", passwordHash = BCryptPasswordEncoder().encode("test-password")))
        val response =
            mockMvc
                .post("/v1/admin/auth/login") {
                    contentType = MediaType.APPLICATION_JSON
                    content = """{"login_id":"operator","password":"test-password"}"""
                }.andExpect { status { isOk() } }
                .andReturn()
                .response
        val token =
            mapper
                .readTree(response.contentAsString)
                .path("data")
                .path("access_token")
                .asText()

        mockMvc
            .get("/v1/admin/reviews") { header(HttpHeaders.AUTHORIZATION, "Bearer $token") }
            .andExpect { status { isOk() } }

        mockMvc
            .get("/v1/reviews") { header(HttpHeaders.AUTHORIZATION, "Bearer $token") }
            .andExpect { status { isUnauthorized() } }

        admin.enabled = false
        adminAccounts.save(admin)

        mockMvc
            .get("/v1/admin/reviews") { header(HttpHeaders.AUTHORIZATION, "Bearer $token") }
            .andExpect { status { isUnauthorized() } }
    }

    @Test
    fun `회원 토큰은 관리자 API에 사용할 수 없다`() {
        mockMvc
            .get("/v1/admin/reviews") { header(HttpHeaders.AUTHORIZATION, "Bearer ${tokens.generateToken(1)}") }
            .andExpect { status { isUnauthorized() } }
    }

    @Test
    fun `복수 항목으로 등록한 공고는 노출할 때만 사용자 검색에 나오고 소프트 삭제된다`() {
        val admin = adminAccounts.save(AdminAccount(loginId = "operator", passwordHash = BCryptPasswordEncoder().encode("test-password")))
        val bearer = "Bearer ${tokens.generateAdminToken(admin.id)}"
        val today = LocalDate.now()
        try {
            s3.createBucket { it.bucket(bucket) }
        } catch (_: BucketAlreadyOwnedByYouException) {
        }
        val posterKey = uploadAsset(bearer, "POSTER", "poster.png", "image/png")
        val formKey = uploadAsset(bearer, "FORM", "application.pdf", "application/pdf")
        val form =
            AdminActivityForm(
                type = ActivityType.EXTRACURRICULAR,
                title = "관리자 공고",
                organizer = "테스트 기관",
                organizerType = OrganizerType.LARGE_CORPORATION,
                audiences = listOf(ParticipantType.UNIVERSITY_STUDENT, ParticipantType.WORKER),
                locations = listOf(LocationType.SEOUL_INCHEON, LocationType.JEJU),
                recruitmentStartDate = today,
                recruitmentEndDate = today.plusDays(1),
                startDate = today.plusDays(2),
                applicationUrl = "https://example.com/apply",
                thumbnailUrl = posterKey,
                uploadFiles = listOf(ActivityUploadFileRequest("application.pdf", formKey)),
                activityField = ActivityFieldType.MENTORING,
                visible = false,
            )
        val created =
            mockMvc
                .post("/v1/admin/activities") {
                    header(HttpHeaders.AUTHORIZATION, bearer)
                    contentType = MediaType.APPLICATION_JSON
                    content = mapper.writeValueAsString(form)
                }.andExpect { status { isOk() } }
                .andReturn()
        val id = mapper.readTree(created.response.contentAsString).path("data").asLong()

        mockMvc
            .get("/v1/admin/activities") { header(HttpHeaders.AUTHORIZATION, bearer) }
            .andExpect { jsonPath("$.data.items[0].id") { value(id) } }
        mockMvc
            .get("/v1/admin/activities/$id") { header(HttpHeaders.AUTHORIZATION, bearer) }
            .andExpect { jsonPath("$.data.locations[1]") { value("JEJU") } }
        mockMvc.get("/v1/activities/$id").andExpect { status { isBadRequest() } }
        val posterUrl = "/v1/activity-files/" + posterKey.removePrefix("activity/")
        val formUrl = "/v1/activity-files/" + formKey.removePrefix("activity/")
        mockMvc.get(posterUrl).andExpect { status { isNotFound() } }
        mockMvc.get(formUrl).andExpect { status { isNotFound() } }

        mockMvc
            .put("/v1/admin/activities/$id") {
                header(HttpHeaders.AUTHORIZATION, bearer)
                contentType = MediaType.APPLICATION_JSON
                content = mapper.writeValueAsString(form.copy(type = ActivityType.SEMINAR))
            }.andExpect { status { isBadRequest() } }

        mockMvc
            .patch("/v1/admin/activities/$id/visibility") {
                header(HttpHeaders.AUTHORIZATION, bearer)
                contentType = MediaType.APPLICATION_JSON
                content = """{"visible":true}"""
            }.andExpect { status { isOk() } }

        mockMvc.get(posterUrl).andExpect {
            status { isOk() }
            content { contentType("image/png") }
        }
        mockMvc.get(formUrl).andExpect {
            status { isOk() }
            header { exists(HttpHeaders.CONTENT_DISPOSITION) }
        }
        mockMvc.get("/v1/activities/$id").andExpect {
            jsonPath("$.data.thumbnail") { value(posterUrl) }
        }

        mockMvc
            .get("/v1/activities") {
                param("category", "EXTRACURRICULAR")
                param("sort", "LATEST")
                param("target", "WORKER")
                param("location", "JEJU")
            }.andExpect { jsonPath("$.data.items[0].id") { value(id) } }

        val member = members.save(Member(name = "테스트 회원", email = "history@example.com"))
        val participation =
            participations.save(
                ActivityParticipation(
                    applicationStatus = ApplicationStatus.ACCEPTED,
                    progressStatus = ProgressStatus.COMPLETED,
                    member = member,
                    activity = activities.findById(id).orElseThrow(),
                ),
            )
        val archive =
            archives.save(
                Archive(
                    userStartDate = today,
                    userEndDate = today,
                    role = RoleType.DEVELOPMENT,
                    detailRole = DetailRoleType.BACKEND,
                    activityRecord = "개인 활동 기록",
                    participation = participation,
                    writeStatus = WriteStatus.COMPLETED,
                ),
            )
        mockMvc
            .delete("/v1/admin/activities/$id") { header(HttpHeaders.AUTHORIZATION, bearer) }
            .andExpect { status { isOk() } }
        mockMvc.get("/v1/activities/$id").andExpect { status { isBadRequest() } }
        mockMvc.get(posterUrl).andExpect { status { isNotFound() } }
        mockMvc.get(formUrl).andExpect { status { isNotFound() } }

        val memberBearer = "Bearer ${tokens.generateToken(member.id)}"
        mockMvc
            .get("/v1/activity-participations/results") { header(HttpHeaders.AUTHORIZATION, memberBearer) }
            .andExpect { jsonPath("$.data.items[0].activity_id") { value(id) } }
        mockMvc
            .get("/v1/archive") {
                header(HttpHeaders.AUTHORIZATION, memberBearer)
                param("activityType", "EXTRACURRICULAR")
            }.andExpect { jsonPath("$.data[0].archive_id") { value(archive.id) } }
    }

    private fun uploadAsset(
        bearer: String,
        kind: String,
        fileName: String,
        contentType: String,
    ): String {
        val bytes = "test-content".toByteArray()
        val issued =
            mockMvc
                .post("/v1/admin/activities/uploads") {
                    header(HttpHeaders.AUTHORIZATION, bearer)
                    this.contentType = MediaType.APPLICATION_JSON
                    content = """{"kind":"$kind","file_name":"$fileName","file_size":${bytes.size}}"""
                }.andExpect { status { isOk() } }
                .andReturn()
        val tempKey =
            mapper
                .readTree(issued.response.contentAsString)
                .path("data")
                .path("object_key")
                .asText()
        s3.putObject({ it.bucket(bucket).key(tempKey).contentType(contentType) }, RequestBody.fromBytes(bytes))

        val permanentKey = tempKey.removePrefix("temp/")
        repeat(2) {
            mockMvc
                .post("/v1/admin/activities/uploads/complete") {
                    header(HttpHeaders.AUTHORIZATION, bearer)
                    this.contentType = MediaType.APPLICATION_JSON
                    content = """{"object_key":"$tempKey"}"""
                }.andExpect {
                    status { isOk() }
                    jsonPath("$.data.object_key") { value(permanentKey) }
                }
        }
        return permanentKey
    }
}
