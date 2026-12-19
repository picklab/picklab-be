package picklab.backend.admin.auth

import jakarta.validation.Valid
import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.Size
import org.springframework.http.CacheControl
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RestController
import picklab.backend.auth.domain.AuthException
import picklab.backend.common.model.ErrorCode
import picklab.backend.common.model.ResponseWrapper
import picklab.backend.common.model.SuccessCode

@RestController
class AdminAuthController(
    private val adminAuthenticationService: AdminAuthenticationService,
) {
    @PostMapping("/v1/admin/auth/login")
    fun login(
        @Valid @RequestBody request: AdminLoginRequest,
    ): ResponseEntity<ResponseWrapper<AdminLoginResponse>> {
        if (request.password.toByteArray(Charsets.UTF_8).size > 72) throw AuthException(ErrorCode.UNAUTHORIZED)
        val token = adminAuthenticationService.login(request.loginId, request.password)
        return ResponseEntity
            .ok()
            .cacheControl(CacheControl.noStore())
            .body(ResponseWrapper.success(SuccessCode.ADMIN_LOGIN, AdminLoginResponse(token)))
    }
}

class AdminLoginRequest(
    @field:NotBlank
    @field:Size(max = 100)
    val loginId: String,
    @field:NotBlank
    @field:Size(max = 72)
    val password: String,
)

data class AdminLoginResponse(
    val accessToken: String,
)
